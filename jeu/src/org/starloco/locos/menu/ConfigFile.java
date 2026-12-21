package org.starloco.locos.menu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Change quelques valeurs de game.config.properties en laissant tout le reste identique
 * a l'octet pres (commentaires, ordre, fins de ligne). Le fichier contient des mots de
 * passe : ce code ne journalise jamais son contenu.
 */
final class ConfigFile {
    private ConfigFile() {
    }

    static synchronized Map<String, String> read(Path file, Iterable<String> keys) throws IOException {
        Properties properties = new Properties();
        try (var in = Files.newInputStream(file)) {
            properties.load(in);
        }
        Map<String, String> values = new HashMap<>();
        for (String key : keys)
            if (properties.getProperty(key) != null) values.put(key, properties.getProperty(key).trim());
        return values;
    }

    static synchronized void write(Path file, Map<String, String> values) throws IOException {
        // ISO-8859-1 : chaque octet correspond a un caractere, rien n'est perdu a la reecriture.
        String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
        String updated = replace(text, values);
        if (updated.equals(text)) return;

        Path target = file.toAbsolutePath();
        Path temp = Files.createTempFile(target.getParent(), "game.config", ".tmp");
        try {
            Files.write(temp, updated.getBytes(StandardCharsets.ISO_8859_1));
            PosixFileAttributeView posix = Files.getFileAttributeView(target, PosixFileAttributeView.class);
            if (posix != null) Files.setPosixFilePermissions(temp, posix.readAttributes().permissions());
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static String replace(String text, Map<String, String> values) {
        String eol = text.contains("\r\n") ? "\r\n" : "\n";
        for (Map.Entry<String, String> entry : values.entrySet()) {
            Matcher matcher = Pattern.compile("(?m)^([ \\t]*" + Pattern.quote(entry.getKey())
                    + "(?:[ \\t]*[=:][ \\t]*|[ \\t]+))([^\\r\\n]*)").matcher(text);
            StringBuilder result = new StringBuilder();
            boolean found = false;
            while (matcher.find()) {
                found = true;
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group(1) + entry.getValue()));
            }
            matcher.appendTail(result);
            if (!found) {
                if (result.length() > 0 && result.charAt(result.length() - 1) != '\n') result.append(eol);
                result.append(entry.getKey()).append(' ').append(entry.getValue()).append(eol);
            }
            text = result.toString();
        }
        return text;
    }
}
