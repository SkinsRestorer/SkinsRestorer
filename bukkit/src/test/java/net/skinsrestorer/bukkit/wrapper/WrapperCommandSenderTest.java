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
package net.skinsrestorer.bukkit.wrapper;

import net.skinsrestorer.api.semver.SemanticVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WrapperCommandSenderTest {
    @Test
    void usesLegacyChatBeforeSpigotChatApi() {
        assertFalse(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("1.8.8")));
        assertFalse(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("1.11.2")));
    }

    @Test
    void usesSpigotChatFrom112Onwards() {
        assertTrue(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("1.12")));
        assertTrue(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("1.12.2")));
        assertTrue(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("1.19.2")));
        assertTrue(WrapperCommandSender.supportsSpigotChat(SemanticVersion.fromString("26.4")));
    }
}
