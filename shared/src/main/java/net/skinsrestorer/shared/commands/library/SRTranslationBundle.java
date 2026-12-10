/*
 * SkinsRestorer
 * Copyright (C) 2026  SkinsRestorer Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package net.skinsrestorer.shared.commands.library;

import org.incendo.cloud.caption.Caption;
import org.incendo.cloud.translations.LocaleExtractor;
import org.incendo.cloud.translations.TranslatedCaptionProvider;
import org.incendo.cloud.translations.TranslationBundle;
import org.incendo.cloud.translations.minecraft.extras.MinecraftExtrasTranslationBundle;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads cloud's translation files without {@link java.util.ResourceBundle.Control}.
 * Cloud's own bundles use a control, which Java rejects in named modules such as NeoForge mods.
 */
public final class SRTranslationBundle<C> implements TranslationBundle<C> {
    private final Class<?> anchor;
    private final String basePath;
    private final LocaleExtractor<C> localeExtractor;
    private final Map<Locale, TranslatedCaptionProvider<C>> translations = new ConcurrentHashMap<>();

    private SRTranslationBundle(Class<?> anchor, String basePath, LocaleExtractor<C> localeExtractor) {
        this.anchor = anchor;
        this.basePath = basePath;
        this.localeExtractor = localeExtractor;
    }

    public static <C> SRTranslationBundle<C> core(LocaleExtractor<C> localeExtractor) {
        return new SRTranslationBundle<>(TranslationBundle.class, "/org/incendo/cloud/core/lang/messages", localeExtractor);
    }

    public static <C> SRTranslationBundle<C> minecraftExtras(LocaleExtractor<C> localeExtractor) {
        return new SRTranslationBundle<>(MinecraftExtrasTranslationBundle.class,
                "/org/incendo/cloud/minecraft/extras/lang/messages", localeExtractor);
    }

    @Override
    public LocaleExtractor<C> localeExtractor() {
        return localeExtractor;
    }

    @Override
    public TranslatedCaptionProvider<C> translations(Locale locale) {
        return translations.computeIfAbsent(locale, this::loadTranslations);
    }

    private TranslatedCaptionProvider<C> loadTranslations(Locale locale) {
        // Load the general file first, so that more specific files replace its entries
        List<String> suffixes = new ArrayList<>();
        suffixes.add("");
        if (!locale.getLanguage().isEmpty()) {
            suffixes.add("_" + locale.getLanguage());
            if (!locale.getCountry().isEmpty()) {
                suffixes.add("_" + locale.getLanguage() + "_" + locale.getCountry());
            }
        }

        Map<String, String> messages = new HashMap<>();
        for (String suffix : suffixes) {
            Properties properties = loadProperties(basePath + suffix + ".properties");
            if (properties != null) {
                properties.forEach((key, value) -> messages.put((String) key, (String) value));
            }
        }

        if (messages.isEmpty()) {
            return TranslatedCaptionProvider.empty();
        }

        return new Translations<>(locale, Map.copyOf(messages));
    }

    private @Nullable Properties loadProperties(String path) {
        // Class#getResourceAsStream can read resources of the class's own module, ClassLoader lookups can not
        try (InputStream stream = anchor.getResourceAsStream(path)) {
            if (stream == null) {
                return null;
            }

            Properties properties = new Properties();
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return properties;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load translations from " + path, e);
        }
    }

    private record Translations<C>(Locale locale, Map<String, String> messages)
            implements TranslatedCaptionProvider<C> {
        @Override
        public boolean isEmpty() {
            return messages.isEmpty();
        }

        @Override
        public @Nullable String provide(Caption caption, C recipient) {
            return messages.get(caption.key());
        }
    }
}
