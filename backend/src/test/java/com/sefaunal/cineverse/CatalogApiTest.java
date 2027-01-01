package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogApiTest extends ApiTest {

    private List<String> searchMovies(String q) {
        return Response.strings(anonymous.get("/movies?sort=title&q=" + enc(q)).items(), "title");
    }

    private List<String> searchActors(String q) {
        return Response.strings(anonymous.get("/actors?q=" + enc(q)).items(), "name");
    }

    // --- shapes -------------------------------------------------------------------------------

    @Test
    void movieDetailHasEverythingAndTheCardIsASubset() {
        String genreId = genre("Drama");
        String languageId = language("English");
        String actorId = actor("Jane Doe");
        String id = createMovie(with(movieData("Long Road", genreId, languageId),
                "description", "A long journey", "releaseDate", "1999-12-31", "rating", 8.4,
                "trailerUrl", "https://video.example.com/1", "actorIds", List.of(actorId))).path("id").asString();

        JsonNode movie = anonymous.get("/movies/" + id).expect(200).json();

        assertThat(movie.propertyNames()).containsExactlyInAnyOrder("id", "title", "description", "releaseDate",
                "rating", "posterUrl", "posterThumbUrl", "theme", "genres", "languages", "trailerUrl", "actors");
        assertThat(movie.path("title").asString()).isEqualTo("Long Road");
        assertThat(movie.path("description").asString()).isEqualTo("A long journey");
        assertThat(movie.path("releaseDate").asString()).isEqualTo("1999-12-31");
        assertThat(movie.path("rating").isNumber()).isTrue();
        assertThat(movie.path("rating").asDouble()).isEqualTo(8.4);
        assertThat(movie.path("trailerUrl").asString()).isEqualTo("https://video.example.com/1");
        assertThat(movie.path("genres").toString()).isEqualTo("[{\"id\":\"%s\",\"name\":\"Drama\"}]".formatted(genreId));
        assertThat(movie.path("languages").toString())
                .isEqualTo("[{\"id\":\"%s\",\"name\":\"English\"}]".formatted(languageId));
        JsonNode cast = movie.path("actors").path(0);
        assertThat(cast.propertyNames()).containsExactlyInAnyOrder("id", "name", "gender", "photoUrl", "photoThumbUrl");
        assertThat(cast.path("id").asString()).isEqualTo(actorId);

        JsonNode card = anonymous.get("/movies").items().getFirst();
        assertThat(card.propertyNames()).containsExactlyInAnyOrder("id", "title", "description", "releaseDate",
                "rating", "posterUrl", "posterThumbUrl", "theme", "genres", "languages");
        card.properties().forEach(field ->
                assertThat(field.getValue()).as(field.getKey()).isEqualTo(movie.path(field.getKey())));
    }

    // --- search -------------------------------------------------------------------------------

    @Test
    void searchMatchesPartOfTheTitleIgnoringCase() {
        String genreId = genre("Drama");
        String languageId = language("English");
        createMovie(movieData("The Long Journey Home", genreId, languageId));
        createMovie(movieData("INCEPTION", genreId, languageId));

        assertThat(searchMovies("oUrN")).containsExactly("The Long Journey Home");
        assertThat(searchMovies("inception")).containsExactly("INCEPTION");
        assertThat(searchMovies("o")).containsExactly("INCEPTION", "The Long Journey Home");
        assertThat(searchMovies("nothing like this")).isEmpty();
        assertThat(searchMovies("")).hasSize(2);
    }

    @Test
    void searchAlsoMatchesActorAndGenreNames() {
        String drama = genre("Drama");
        String comedy = genre("Comedy");
        String languageId = language("French");
        String actorId = actor("Jane Doe");
        createMovie(with(movieData("One", drama, languageId), "actorIds", List.of(actorId)));
        createMovie(movieData("Two", comedy, languageId));
        createMovie(movieData("Comedy Night", drama, languageId));

        assertThat(searchMovies("jan")).containsExactly("One");
        assertThat(searchMovies("COMED")).containsExactlyInAnyOrder("Two", "Comedy Night");
        assertThat(searchMovies("frenc")).as("languages are not searched").isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"(", ")", ".*", "[", "]", "{", "}", "\\", "^", "$", "+", "?", "|", "*", "\\E", "\\Q.*\\E", "."})
    void regexCharactersAreSearchedLiterally(String text) {
        String genreId = genre("Drama");
        String languageId = language("English");
        createMovie(movieData("Plain", genreId, languageId));
        createMovie(movieData("Odd " + text + " One", genreId, languageId));
        actor("Plain Name");
        actor("Odd " + text + " Name");

        assertThat(searchMovies(text)).containsExactly("Odd " + text + " One");
        assertThat(searchActors(text)).containsExactly("Odd " + text + " Name");
        assertThat(admin.get("/admin/users?q=" + enc("(" + text)).items()).isEmpty();
    }

    @Test
    void filtersAndSearchAreCombinedWithAnd() {
        String drama = genre("Drama");
        String comedy = genre("Comedy");
        String languageId = language("English");
        String ada = actor("Ada");
        String ben = actor("Ben");
        createMovie(with(movieData("Blue House", drama, languageId), "actorIds", List.of(ada)));
        createMovie(with(movieData("Blue Sea", drama, languageId), "actorIds", List.of(ben)));
        createMovie(with(movieData("Blue Road", comedy, languageId), "actorIds", List.of(ada)));
        createMovie(with(movieData("Black Road", drama, languageId), "genreIds", List.of(drama, comedy),
                "actorIds", List.of(ada, ben)));

        assertThat(titles("genreId=" + drama)).containsExactlyInAnyOrder("Blue House", "Blue Sea", "Black Road");
        assertThat(titles("actorId=" + ben)).containsExactlyInAnyOrder("Blue Sea", "Black Road");
        assertThat(titles("genreId=" + drama + "&actorId=" + ada)).containsExactlyInAnyOrder("Blue House", "Black Road");
        assertThat(titles("genreId=" + drama + "&actorId=" + ada + "&q=blue")).containsExactly("Blue House");
        assertThat(titles("genreId=65a000000000000000000001")).isEmpty();
    }

    private List<String> titles(String query) {
        return Response.strings(anonymous.get("/movies?" + query).items(), "title");
    }

    // --- sorting ------------------------------------------------------------------------------

    @Test
    void sortOrders() {
        String genreId = genre("Drama");
        String languageId = language("English");
        createMovie(with(movieData("Bravo", genreId, languageId), "rating", 9.5, "releaseDate", "2001-01-01"));
        nextMillisecond();
        createMovie(with(movieData("Alpha", genreId, languageId), "rating", 2, "releaseDate", "2020-01-01"));
        nextMillisecond();
        createMovie(with(movieData("Charlie", genreId, languageId), "rating", 10, "releaseDate", "1950-01-01"));

        assertThat(titles("")).containsExactly("Charlie", "Alpha", "Bravo");
        assertThat(titles("sort=newest")).containsExactly("Charlie", "Alpha", "Bravo");
        assertThat(titles("sort=release")).containsExactly("Alpha", "Bravo", "Charlie");
        assertThat(titles("sort=rating")).containsExactly("Charlie", "Bravo", "Alpha");
        assertThat(titles("sort=title")).containsExactly("Alpha", "Bravo", "Charlie");
    }

    @Test
    void unknownSortIsNotAServerError() {
        assertThat(anonymous.get("/movies?sort=password").status()).isIn(200, 400);
    }

    // --- paging -------------------------------------------------------------------------------

    @Test
    void pagesPartitionTheResult() {
        String genreId = genre("Drama");
        String languageId = language("English");
        for (String title : List.of("A", "B", "C", "D", "E")) {
            createMovie(movieData(title, genreId, languageId));
        }

        Response first = anonymous.get("/movies?sort=title&page=0&size=2");
        assertThat(Response.strings(first.items(), "title")).containsExactly("A", "B");
        JsonNode envelope = first.json();
        assertThat(envelope.propertyNames()).containsExactlyInAnyOrder("items", "page", "size", "totalItems", "totalPages");
        assertThat(envelope.path("page").asInt()).isZero();
        assertThat(envelope.path("size").asInt()).isEqualTo(2);
        assertThat(envelope.path("totalItems").asInt()).isEqualTo(5);
        assertThat(envelope.path("totalPages").asInt()).isEqualTo(3);
        assertThat(titles("sort=title&page=1&size=2")).containsExactly("C", "D");
        assertThat(titles("sort=title&page=2&size=2")).containsExactly("E");

        Response beyond = anonymous.get("/movies?page=7&size=2");
        assertThat(beyond.items()).isEmpty();
        assertThat(beyond.json().path("totalItems").asInt()).isEqualTo(5);
    }

    @Test
    void emptyPageEnvelope() {
        JsonNode page = anonymous.get("/movies").expect(200).json();
        assertThat(page.path("items").isEmpty()).isTrue();
        assertThat(page.path("page").asInt()).isZero();
        assertThat(page.path("size").asInt()).isEqualTo(20);
        assertThat(page.path("totalItems").asInt()).isZero();
        assertThat(page.path("totalPages").asInt()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/movies", "/actors", "/movies/{movie}/comments", "/admin/users"})
    void pagingBoundsApplyToEveryList(String template) {
        String path = template.replace("{movie}", createMovie("Film").path("id").asString());
        for (String invalid : List.of("page=-1", "size=0", "size=-1", "size=101", "page=x", "size=x")) {
            admin.get(path + "?" + invalid).problem(400);
        }
        assertThat(admin.get(path).expect(200).json().path("size").asInt()).isEqualTo(20);
        assertThat(admin.get(path + "?size=1").expect(200).json().path("size").asInt()).isEqualTo(1);
        assertThat(admin.get(path + "?size=100").expect(200).json().path("size").asInt()).isEqualTo(100);
        assertThat(admin.get(path + "?page=2147483647&size=100").status()).isIn(200, 400);
    }

    // --- random and similar -------------------------------------------------------------------

    @Test
    void randomIsNotFoundWithoutMovies() {
        anonymous.get("/movies/random").problem(404);
    }

    @Test
    void randomNeverReturnsTheExcludedMovie() {
        String genreId = genre("Drama");
        String languageId = language("English");
        String first = createMovie(movieData("One", genreId, languageId)).path("id").asString();
        String second = createMovie(movieData("Two", genreId, languageId)).path("id").asString();
        for (int i = 0; i < 15; i++) {
            JsonNode card = anonymous.get("/movies/random?exclude=" + first).expect(200).json();
            assertThat(card.path("id").asString()).isEqualTo(second);
            assertThat(card.has("posterUrl")).isTrue();
        }
        assertThat(anonymous.get("/movies/random").expect(200).json().path("id").asString()).isIn(first, second);
    }

    @Test
    void randomReturnsTheOnlyMovieEvenWhenItIsExcluded() {
        String only = createMovie("Only").path("id").asString();
        assertThat(anonymous.get("/movies/random?exclude=" + only).expect(200).json().path("id").asString())
                .isEqualTo(only);
    }

    @Test
    void similarMoviesShareAGenre() {
        String drama = genre("Drama");
        String comedy = genre("Comedy");
        String languageId = language("English");
        String subject = createMovie(movieData("Subject", drama, languageId)).path("id").asString();
        String related = createMovie(with(movieData("Similar", drama, languageId),
                "genreIds", List.of(comedy, drama))).path("id").asString();
        createMovie(movieData("Unrelated", comedy, languageId));

        assertThat(Response.strings(anonymous.get("/movies/" + subject + "/similar").array(), "id"))
                .containsExactly(related);
    }

    @Test
    void atMostFourSimilarMovies() {
        String drama = genre("Drama");
        String languageId = language("English");
        String subject = createMovie(movieData("Subject", drama, languageId)).path("id").asString();
        for (int i = 0; i < 5; i++) {
            createMovie(movieData("Similar " + i, drama, languageId));
        }
        assertThat(Response.strings(anonymous.get("/movies/" + subject + "/similar").array(), "id"))
                .hasSize(4).doesNotHaveDuplicates().doesNotContain(subject);
    }

    // --- actors, genres, languages ------------------------------------------------------------

    @Test
    void actorsAreSortedByNameAndSearchable() {
        actor("Carl");
        actor("Ada");
        actor("Beth");
        assertThat(searchActors("")).containsExactly("Ada", "Beth", "Carl");
        assertThat(searchActors("BET")).containsExactly("Beth");
        assertThat(Response.strings(anonymous.get("/actors?page=1&size=2").items(), "name")).containsExactly("Carl");
    }

    @Test
    void genresAndLanguagesAreSortedByName() {
        List.of("Horror", "Action", "Drama").forEach(this::genre);
        List.of("English", "Dutch").forEach(this::language);

        List<JsonNode> genres = anonymous.get("/genres").array();
        assertThat(Response.strings(genres, "name")).containsExactly("Action", "Drama", "Horror");
        assertThat(genres.getFirst().propertyNames()).containsExactlyInAnyOrder("id", "name");
        assertThat(Response.strings(anonymous.get("/languages").array(), "name")).containsExactly("Dutch", "English");
    }

    @Test
    void sortingByNameIgnoresCase() {
        List.of("beta", "Alpha", "Gamma").forEach(this::genre);
        assertThat(Response.strings(anonymous.get("/genres").array(), "name")).containsExactly("Alpha", "beta", "Gamma");
    }

    @Test
    void renamedGenreShowsUpOnItsMovies() {
        String genreId = genre("Drama");
        Map<String, Object> data = movieData("Film", genreId, language("English"));
        createMovie(data);
        admin.put("/admin/genres/" + genreId, map("name", "Thriller")).expect(200);

        assertThat(searchMovies("thriller")).containsExactly("Film");
        assertThat(searchMovies("drama")).isEmpty();
        assertThat(anonymous.get("/movies").items().getFirst().path("genres").path(0).path("name").asString())
                .isEqualTo("Thriller");
    }
}
