package com.veba.sticker.manager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.util.*;

public class LanguageAnalysisTest {

    private Set<String> getKeysDeep(YamlConfiguration yaml) {
        return yaml.getKeys(true);
    }

    @Test
    void testAuditAllLanguages() throws Exception {
        File dir = new File("src/main/resources/languages");
        File[] files = dir.listFiles((d, name) -> name.endsWith(".yml"));
        assert files != null;

        Map<String, YamlConfiguration> configs = new TreeMap<>();
        Map<String, Set<String>> keysMap = new TreeMap<>();
        Set<String> allKeys = new TreeSet<>();

        for (File f : files) {
            String lang = f.getName().substring(0, f.getName().length() - 4);
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
            configs.put(lang, cfg);
            Set<String> k = getKeysDeep(cfg);
            keysMap.put(lang, k);
            allKeys.addAll(k);
        }

        System.out.println("=== LANGUAGE AUDIT SUMMARY ===");
        System.out.println("Total files: " + configs.size());
        System.out.println("Total unique keys across all languages: " + allKeys.size());
        for (Map.Entry<String, Set<String>> e : keysMap.entrySet()) {
            System.out.printf("%-4s: %4d keys (File size: %d bytes)%n",
                    e.getKey(), e.getValue().size(), new File(dir, e.getKey() + ".yml").length());
        }

        YamlConfiguration en = configs.get("en");
        YamlConfiguration tr = configs.get("tr");
        Set<String> enKeys = keysMap.get("en");
        Set<String> trKeys = keysMap.get("tr");

        Set<String> inTrNotEn = new TreeSet<>(trKeys);
        inTrNotEn.removeAll(enKeys);
        System.out.println("\n=== KEYS IN TR.YML BUT MISSING IN EN.YML (" + inTrNotEn.size() + ") ===");
        for (String k : inTrNotEn) {
            System.out.println("  " + k + " = " + tr.get(k));
        }

        Set<String> inEnNotTr = new TreeSet<>(enKeys);
        inEnNotTr.removeAll(trKeys);
        System.out.println("\n=== KEYS IN EN.YML BUT MISSING IN TR.YML (" + inEnNotTr.size() + ") ===");
        for (String k : inEnNotTr) {
            System.out.println("  " + k + " = " + en.get(k));
        }

        assertEquals(0, inTrNotEn.size(), "No keys in tr.yml should be missing from en.yml");
        assertEquals(0, inEnNotTr.size(), "No keys in en.yml should be missing from tr.yml");

        // Check each other language against enKeys
        System.out.println("\n=== MISSING KEYS IN OTHER LANGUAGES (compared to en) ===");
        Set<String> missingInDe = new TreeSet<>(enKeys);
        missingInDe.removeAll(keysMap.get("de"));

        for (Map.Entry<String, Set<String>> e : keysMap.entrySet()) {
            String lang = e.getKey();
            if (lang.equals("en")) continue;
            Set<String> missing = new TreeSet<>(enKeys);
            missing.removeAll(e.getValue());
            System.out.println("Language '" + lang + "' missing count: " + missing.size());
            assertEquals(0, missing.size(), "Language '" + lang + "' must have zero missing keys compared to en.yml");
            assertEquals(enKeys.size(), e.getValue().size(), "Language '" + lang + "' must have exactly the same key count as en.yml");
        }

        // Dump missing key values in EN and TR to build/missing_keys.txt
        File out = new File("build/missing_keys_dump.txt");
        try (java.io.PrintWriter pw = new java.io.PrintWriter(out, "UTF-8")) {
            for (String k : missingInDe) {
                if (en.isConfigurationSection(k)) continue; // skip parent sections
                Object enVal = en.get(k);
                Object trVal = tr.get(k);
                pw.println("KEY: " + k);
                pw.println("EN: " + enVal);
                pw.println("TR: " + trVal);
                pw.println("---");
            }
        }
        System.out.println("Dumped missing keys to " + out.getAbsolutePath());
    }
}
