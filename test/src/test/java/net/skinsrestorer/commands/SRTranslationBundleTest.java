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
package net.skinsrestorer.commands;

import net.skinsrestorer.shared.commands.library.SRTranslationBundle;
import org.incendo.cloud.caption.Caption;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SRTranslationBundleTest {
    private static final Caption BOOLEAN_FAILURE = Caption.of("argument.parse.failure.boolean");
    private static final Caption HELP = Caption.of("help.minecraft.help");

    @Test
    void loadsLanguageFile() {
        SRTranslationBundle<Locale> bundle = SRTranslationBundle.core(locale -> locale);

        assertEquals("Ein Boolean konnte aus '<input>' nicht erkannt werden",
                bundle.provide(BOOLEAN_FAILURE, Locale.GERMAN));
    }

    @Test
    void countryFallsBackToLanguage() {
        SRTranslationBundle<Locale> bundle = SRTranslationBundle.core(locale -> locale);

        assertEquals(bundle.provide(BOOLEAN_FAILURE, Locale.GERMAN),
                bundle.provide(BOOLEAN_FAILURE, Locale.of("de", "AT")));
    }

    @Test
    void unknownLanguageFallsBackToEnglish() {
        SRTranslationBundle<Locale> bundle = SRTranslationBundle.core(locale -> locale);

        assertEquals("Could not parse boolean from '<input>'",
                bundle.provide(BOOLEAN_FAILURE, Locale.of("xx")));
    }

    @Test
    void loadsMinecraftExtrasTranslations() {
        SRTranslationBundle<Locale> bundle = SRTranslationBundle.minecraftExtras(locale -> locale);

        assertEquals("Hilfe", bundle.provide(HELP, Locale.GERMAN));
        assertEquals("Help", bundle.provide(HELP, Locale.ENGLISH));
    }
}
