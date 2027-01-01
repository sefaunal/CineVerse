package com.sefaunal.cineverse;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Both message files have to offer exactly the same messages. */
class MessageFilesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)");

    private static Map<String, String> load(String name) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve(name))) {
            properties.load(reader);
        }
        return properties.stringPropertyNames().stream()
                .collect(Collectors.toMap(key -> key, properties::getProperty, (a, b) -> a, TreeMap::new));
    }

    private static Map<String, List<String>> placeholders(Map<String, String> messages) {
        Map<String, List<String>> result = new TreeMap<>();
        messages.forEach((key, text) ->
                result.put(key, PLACEHOLDER.matcher(text).results().map(match -> match.group(1)).distinct().sorted().toList()));
        return result;
    }

    @Test
    void keysAndPlaceholdersAreIdentical() throws IOException {
        Map<String, String> english = load("messages.properties");
        Map<String, String> turkish = load("messages_tr.properties");
        assertThat(english).isNotEmpty();
        assertThat(new TreeSet<>(turkish.keySet())).isEqualTo(new TreeSet<>(english.keySet()));
        assertThat(placeholders(turkish)).isEqualTo(placeholders(english));
    }

    @Test
    void everyMessageHasItsOwnTextInBothLanguages() throws IOException {
        Map<String, String> english = load("messages.properties");
        Map<String, String> turkish = load("messages_tr.properties");
        assertThat(english).allSatisfy((key, text) -> assertThat(text).isNotBlank().matches("\\p{ASCII}+"));
        assertThat(turkish).allSatisfy((key, text) -> assertThat(text).isNotBlank().isNotEqualTo(english.get(key)));
    }

    /** MessageFormat swallows a single apostrophe, and the placeholder after it. */
    @Test
    void apostrophesAreEscapedWhereTheyNeedToBe() throws IOException {
        for (String name : List.of("messages.properties", "messages_tr.properties")) {
            load(name).forEach((key, text) -> {
                if (Pattern.compile("\\{\\d").matcher(text).find()) {
                    assertThat(text.replace("''", "")).as("%s in %s", key, name).doesNotContain("'");
                }
            });
        }
    }

    @Test
    void noOtherLanguageFilesAreLeftBehind() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            assertThat(files.map(f -> f.getFileName().toString()).filter(f -> f.matches(".*_[a-z]{2}\\.properties")))
                    .containsExactly("messages_tr.properties");
        }
    }
}
