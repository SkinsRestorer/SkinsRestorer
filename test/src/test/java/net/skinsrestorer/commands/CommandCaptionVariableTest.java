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

import ch.jalu.configme.SettingsManager;
import net.skinsrestorer.api.property.SkinVariant;
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.shared.commands.library.annotations.CommandPermission;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlatformAdapter;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.subjects.SRCommandSender;
import net.skinsrestorer.shared.subjects.SRPlayer;
import net.skinsrestorer.shared.subjects.messages.ComponentString;
import net.skinsrestorer.shared.subjects.messages.SkinsRestorerLocale;
import net.skinsrestorer.shared.subjects.permissions.Permission;
import net.skinsrestorer.shared.subjects.permissions.PermissionRegistry;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.annotation.specifier.Quoted;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

class CommandCaptionVariableTest {
    private CommandManager<SRCommandSender> cloudManager;
    private SRPlayer player;

    @BeforeEach
    void setUp() {
        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());

        SRCommandManager srManager = new SRCommandManager(platform, mock(SRLogger.class), mock(SkinsRestorerLocale.class),
                mock(SettingsManager.class), new AdapterReference(), mock(PlayerStorageImpl.class));
        srManager.registerCommand(new TestCommand());
        cloudManager = srManager.getCommandManager();

        player = mock(SRPlayer.class);
        when(player.getLocale()).thenReturn(Locale.ENGLISH);
        when(player.hasPermission(any(PermissionRegistry.class))).thenReturn(true);
        when(player.hasPermission(any(Permission.class))).thenReturn(true);
    }

    @Test
    void invalidEnumValueListsAcceptableValues() {
        String message = runAndGetMessage("test set fsaf");

        assertTrue(message.contains("fsaf"), message);
        assertTrue(message.contains("classic") && message.contains("slim"), message);
        assertFalse(message.contains("acceptablevalues"), message);
    }

    @Test
    void inputIsShownLiterallyInsteadOfParsedAsMiniMessage() {
        String message = runAndGetMessage("test set <obf>fsaf");

        assertTrue(message.contains("fsaf"), message);
        assertTrue(message.contains("<obf>") || message.contains("\\u003cobf\\u003e"), message);
        assertFalse(message.contains("\"obfuscated\":true"), message);
    }

    @Test
    void invalidQuotedStringShowsStringMode() {
        String message = runAndGetMessage("test say \"unclosed");

        assertTrue(message.contains("quoted"), message);
        assertFalse(message.contains("stringmode"), message);
    }

    private String runAndGetMessage(String command) {
        // The parse failure still completes the future exceptionally after the handler sent its message
        cloudManager.commandExecutor().executeCommand(player, command).exceptionally(throwable -> null).join();

        List<String> messages = mockingDetails(player).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("sendMessage"))
                .map(invocation -> invocation.getArgument(0))
                .filter(ComponentString.class::isInstance)
                .map(argument -> ((ComponentString) argument).jsonString().toLowerCase(Locale.ROOT))
                .toList();
        assertEquals(1, messages.size(), messages.toString());
        return messages.getFirst();
    }

    @Command("test")
    public static class TestCommand {
        @Command("set <skinVariant>")
        @CommandPermission(PermissionRegistry.SKIN_SET)
        public void setVariant(SRPlayer player, @Argument("skinVariant") SkinVariant skinVariant) {
        }

        @Command("say <text>")
        @CommandPermission(PermissionRegistry.SKIN_SET)
        public void say(SRPlayer player, @Argument("text") @Quoted String text) {
        }
    }

    private static final class TestCommandManager extends CommandManager<SRCommandSender> {
        private TestCommandManager() {
            super(ExecutionCoordinator.simpleCoordinator(), CommandRegistrationHandler.nullCommandRegistrationHandler());
        }

        @Override
        public boolean hasPermission(SRCommandSender sender, String permission) {
            return false;
        }
    }
}
