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
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
        String actorId = actor("Zeynep Kaya");
        String id = createMovie(with(movieData("Uzak Yol", genreId, languageId),
                "description", "Uzun bir yolculuk", "releaseDate", "1999-12-31", "rating", 8.4,
                "trailerUrl", "https://video.example.com/1", "actorIds", List.of(actorId))).path("id").asString();

        JsonNode movie = anonymous.get("/movies/" + id).expect(200).json();

        assertThat(movie.propertyNames()).containsExactlyInAnyOrder("id", "title", "description", "releaseDate",
                "rating", "posterUrl", "posterThumbUrl", "theme", "genres", "languages", "trailerUrl", "actors");
        assertThat(movie.path("title").asString()).isEqualTo("Uzak Yol");
        assertThat(movie.path("description").asString()).isEqualTo("Uzun bir yolculuk");
        assertThat(movie.path("releaseDate").asString()).isEqualTo("1999-12-31");
        assertThat(movie.path("rating").isNumber()).isTrue();
        assertThat(movie.path("rating").asDouble()).isEqualTo(8.4);
        assertThat(movie.path("trailerUrl").asString()).isEqualTo("https://video.example.com/1");
        assertThat(movie.path("genres").toString()).isEqualTo("[{\"id\":\"%s\",\"name\":\"Dram\"}]".formatted(genreId));
        assertThat(movie.path("languages").toString())
                .isEqualTo("[{\"id\":\"%s\",\"name\":\"Türkçe\"}]".formatted(languageId));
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
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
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
        String drama = genre("Dram");
        String comedy = genre("Komedi");
        String languageId = language("Fransızca");
        String actorId = actor("Zeynep Kaya");
        createMovie(with(movieData("Bir", drama, languageId), "actorIds", List.of(actorId)));
        createMovie(movieData("İki", comedy, languageId));
        createMovie(movieData("Komedi Gecesi", drama, languageId));

        assertThat(searchMovies("zeyn")).containsExactly("Bir");
        assertThat(searchMovies("KOMED")).containsExactlyInAnyOrder("İki", "Komedi Gecesi");
        assertThat(searchMovies("fransız")).as("languages are not searched").isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"(", ")", ".*", "[", "]", "{", "}", "\\", "^", "$", "+", "?", "|", "*", "\\E", "\\Q.*\\E", "."})
    void regexCharactersAreSearchedLiterally(String text) {
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
        createMovie(movieData("Plain", genreId, languageId));
        createMovie(movieData("Odd " + text + " One", genreId, languageId));
        actor("Plain Name");
        actor("Odd " + text + " Name");

        assertThat(searchMovies(text)).containsExactly("Odd " + text + " One");
        assertThat(searchActors(text)).containsExactly("Odd " + text + " Name");
        assertThat(admin.get("/admin/users?q=" + enc("(" + text)).items()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"Çığlık,çığ", "ŞÖFÖR,şöför", "gümüş,GÜMÜŞ", "Dağ,DAĞ"})
    void searchIgnoresCaseOfTurkishLetters(String title, String query) {
        createMovie(title);
        actor(title + " Oyuncu");
        assertThat(searchMovies(query)).containsExactly(title);
        assertThat(searchActors(query)).containsExactly(title + " Oyuncu");
    }

    @ParameterizedTest
    @CsvSource({"İstanbul,istanbul", "istasyon,İSTASYON", "ISSIZ Ada,ıssız", "ıhlamur,IHLAMUR"})
    void searchTreatsDottedAndDotlessITheTurkishWay(String title, String query) {
        createMovie(title);
        assertThat(searchMovies(query)).containsExactly(title);
    }

    @Test
    void filtersAndSearchAreCombinedWithAnd() {
        String drama = genre("Dram");
        String comedy = genre("Komedi");
        String languageId = language("Türkçe");
        String ada = actor("Ada");
        String can = actor("Can");
        createMovie(with(movieData("Mavi Ev", drama, languageId), "actorIds", List.of(ada)));
        createMovie(with(movieData("Mavi Deniz", drama, languageId), "actorIds", List.of(can)));
        createMovie(with(movieData("Mavi Yol", comedy, languageId), "actorIds", List.of(ada)));
        createMovie(with(movieData("Kara Yol", drama, languageId), "genreIds", List.of(drama, comedy),
                "actorIds", List.of(ada, can)));

        assertThat(titles("genreId=" + drama)).containsExactlyInAnyOrder("Mavi Ev", "Mavi Deniz", "Kara Yol");
        assertThat(titles("actorId=" + can)).containsExactlyInAnyOrder("Mavi Deniz", "Kara Yol");
        assertThat(titles("genreId=" + drama + "&actorId=" + ada)).containsExactlyInAnyOrder("Mavi Ev", "Kara Yol");
        assertThat(titles("genreId=" + drama + "&actorId=" + ada + "&q=mavi")).containsExactly("Mavi Ev");
        assertThat(titles("genreId=65a000000000000000000001")).isEmpty();
    }

    private List<String> titles(String query) {
        return Response.strings(anonymous.get("/movies?" + query).items(), "title");
    }

    // --- sorting ------------------------------------------------------------------------------

    @Test
    void sortOrders() {
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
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
    void titlesAreSortedByTheTurkishAlphabet() {
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
        List<String> sorted = List.of("Ceviz", "Çam", "Dal", "Gaz", "Ğ", "Hal", "Ilgaz", "İzmir", "Jale",
                "Oba", "Öz", "Para", "Sal", "Şal", "Tuz", "Uç", "Üç", "Var");
        sorted.reversed().forEach(title -> createMovie(movieData(title, genreId, languageId)));
        assertThat(titles("sort=title")).containsExactlyElementsOf(sorted);
    }

    @Test
    void unknownSortIsNotAServerError() {
        assertThat(anonymous.get("/movies?sort=password").status()).isIn(200, 400);
    }

    // --- paging -------------------------------------------------------------------------------

    @Test
    void pagesPartitionTheResult() {
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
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
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
        String first = createMovie(movieData("Bir", genreId, languageId)).path("id").asString();
        String second = createMovie(movieData("İki", genreId, languageId)).path("id").asString();
        for (int i = 0; i < 15; i++) {
            JsonNode card = anonymous.get("/movies/random?exclude=" + first).expect(200).json();
            assertThat(card.path("id").asString()).isEqualTo(second);
            assertThat(card.has("posterUrl")).isTrue();
        }
        assertThat(anonymous.get("/movies/random").expect(200).json().path("id").asString()).isIn(first, second);
    }

    @Test
    void randomReturnsTheOnlyMovieEvenWhenItIsExcluded() {
        String only = createMovie("Tek").path("id").asString();
        assertThat(anonymous.get("/movies/random?exclude=" + only).expect(200).json().path("id").asString())
                .isEqualTo(only);
    }

    @Test
    void similarMoviesShareAGenre() {
        String drama = genre("Dram");
        String comedy = genre("Komedi");
        String languageId = language("Türkçe");
        String subject = createMovie(movieData("Konu", drama, languageId)).path("id").asString();
        String related = createMovie(with(movieData("Benzer", drama, languageId),
                "genreIds", List.of(comedy, drama))).path("id").asString();
        createMovie(movieData("Alakasız", comedy, languageId));

        assertThat(Response.strings(anonymous.get("/movies/" + subject + "/similar").array(), "id"))
                .containsExactly(related);
    }

    @Test
    void atMostFourSimilarMovies() {
        String drama = genre("Dram");
        String languageId = language("Türkçe");
        String subject = createMovie(movieData("Konu", drama, languageId)).path("id").asString();
        for (int i = 0; i < 5; i++) {
            createMovie(movieData("Benzer " + i, drama, languageId));
        }
        assertThat(Response.strings(anonymous.get("/movies/" + subject + "/similar").array(), "id"))
                .hasSize(4).doesNotHaveDuplicates().doesNotContain(subject);
    }

    // --- actors, genres, languages ------------------------------------------------------------

    @Test
    void actorsAreSortedByNameAndSearchable() {
        actor("Cem");
        actor("Ada");
        actor("Banu");
        assertThat(searchActors("")).containsExactly("Ada", "Banu", "Cem");
        assertThat(searchActors("BAN")).containsExactly("Banu");
        assertThat(Response.strings(anonymous.get("/actors?page=1&size=2").items(), "name")).containsExactly("Cem");
    }

    @Test
    void genresAndLanguagesAreSortedByName() {
        List.of("Korku", "Aksiyon", "Dram").forEach(this::genre);
        List.of("Türkçe", "Almanca").forEach(this::language);

        List<JsonNode> genres = anonymous.get("/genres").array();
        assertThat(Response.strings(genres, "name")).containsExactly("Aksiyon", "Dram", "Korku");
        assertThat(genres.getFirst().propertyNames()).containsExactlyInAnyOrder("id", "name");
        assertThat(Response.strings(anonymous.get("/languages").array(), "name")).containsExactly("Almanca", "Türkçe");
    }

    @Test
    void sortingByNameIgnoresCase() {
        List.of("beta", "Alfa", "Gama").forEach(this::genre);
        assertThat(Response.strings(anonymous.get("/genres").array(), "name")).containsExactly("Alfa", "beta", "Gama");
    }

    @Test
    void renamedGenreShowsUpOnItsMovies() {
        String genreId = genre("Dram");
        Map<String, Object> data = movieData("Film", genreId, language("Türkçe"));
        createMovie(data);
        admin.put("/admin/genres/" + genreId, map("name", "Gerilim")).expect(200);

        assertThat(searchMovies("gerilim")).containsExactly("Film");
        assertThat(searchMovies("dram")).isEmpty();
        assertThat(anonymous.get("/movies").items().getFirst().path("genres").path(0).path("name").asString())
                .isEqualTo("Gerilim");
    }
}
