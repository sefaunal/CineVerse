package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Turkish letters in names: the only tests whose data has to be Turkish. */
class TurkishTextTest extends ApiTest {

    private List<String> search(String kind, String q, String field) {
        return Response.strings(anonymous.get("/" + kind + "?q=" + enc(q)).items(), field);
    }

    @Test
    void textSurvivesTheRoundTrip() {
        String title = "Çığlık Ağacı: Şöför, Üç Gün, İstanbul";
        JsonNode movie = createMovie(title);
        assertThat(anonymous.get("/movies/" + movie.path("id").asString()).json().path("title").asString()).isEqualTo(title);
    }

    @ParameterizedTest
    @CsvSource({"Çığlık,çığ", "ŞÖFÖR,şöför", "gümüş,GÜMÜŞ", "Dağ,DAĞ"})
    void searchIgnoresCaseOfTurkishLetters(String name, String query) {
        createMovie(name);
        actor(name);
        assertThat(search("movies", query, "title")).containsExactly(name);
        assertThat(search("actors", query, "name")).containsExactly(name);
    }

    @ParameterizedTest
    @CsvSource({"İstanbul,istanbul", "istasyon,İSTASYON", "ISSIZ Ada,ıssız", "ıhlamur,IHLAMUR"})
    void searchTreatsDottedAndDotlessITheTurkishWay(String title, String query) {
        createMovie(title);
        assertThat(search("movies", query, "title")).containsExactly(title);
    }

    @Test
    void titlesAreSortedByTheTurkishAlphabet() {
        String genreId = genre("Drama");
        String languageId = language("English");
        List<String> sorted = List.of("Ceviz", "Çam", "Dal", "Gaz", "Ğ", "Hal", "Ilgaz", "İzmir", "Jale",
                "Oba", "Öz", "Para", "Sal", "Şal", "Tuz", "Uç", "Üç", "Var");
        sorted.reversed().forEach(title -> createMovie(movieData(title, genreId, languageId)));
        assertThat(Response.strings(anonymous.get("/movies?sort=title").items(), "title")).containsExactlyElementsOf(sorted);
    }

    @ParameterizedTest
    @CsvSource({"Yıldız,YILDIZ", "İstanbul,istanbul", "Şöför,ŞÖFÖR"})
    void uniquenessIgnoresCaseOfTurkishLetters(String name, String sameName) {
        String genreId = genre(name);
        String languageId = language(name);
        actor(name);
        createMovie(movieData(name, genreId, languageId));

        List<Response> duplicates = List.of(
                admin.post("/admin/genres", map("name", sameName)),
                admin.post("/admin/languages", map("name", sameName)),
                admin.post("/admin/actors", Multipart.data(map("name", sameName, "gender", "MALE"))),
                admin.post("/admin/movies", Multipart.data(movieData(sameName, genreId, languageId))
                        .withImage(Images.png(TEAL))));

        assertThat(duplicates).extracting(Response::status).containsExactly(409, 409, 409, 409);
    }

    @Test
    void lettersWithAndWithoutMarksAreDifferentNames() {
        genre("Sal");
        genre("Şal");
        genre("Uc");
        genre("Üç");
        assertThat(anonymous.get("/genres").array()).hasSize(4);
    }
}
