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
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlatformAdapter;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.subjects.SRCommandSender;
import net.skinsrestorer.shared.subjects.SRPlayer;
import net.skinsrestorer.shared.subjects.messages.ComponentHelper;
import net.skinsrestorer.shared.subjects.messages.ComponentString;
import net.skinsrestorer.shared.subjects.messages.SkinsRestorerLocale;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.caption.CaptionProvider;
import org.incendo.cloud.caption.StandardCaptionKeys;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.incendo.cloud.parser.ParserDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommandExceptionFormattingTest {
    private CommandManager<SRCommandSender> cloudManager;
    private SRLogger logger;
    private SRPlayer player;

    @BeforeEach
    void setUp() {
        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());

        logger = mock(SRLogger.class);
        SRCommandManager srManager = new SRCommandManager(platform, logger, mock(SkinsRestorerLocale.class),
                mock(SettingsManager.class), new AdapterReference(), mock(PlayerStorageImpl.class));
        cloudManager = srManager.getCommandManager();

        // Same as editing Cloud's messages.properties, which is what the issue does
        cloudManager.captionRegistry().registerProvider(CaptionProvider.<SRCommandSender>constantProvider()
                .putCaption(StandardCaptionKeys.EXCEPTION_NO_SUCH_COMMAND, "<dark_red>Unknown command: <gray><command>")
                .putCaption(StandardCaptionKeys.EXCEPTION_UNEXPECTED, "<dark_red>Something went wrong")
                .build());
        cloudManager.command(cloudManager.commandBuilder("broken")
                .required("value", ParserDescriptor.<SRCommandSender, String>of((context, input) -> {
                    throw new IllegalStateException("Broken parser");
                }, String.class)));

        player = mock(SRPlayer.class);
        when(player.getLocale()).thenReturn(Locale.ENGLISH);
    }

    @Test
    void unknownCommandMessageUsesMiniMessage() {
        ComponentString message = runAndGetMessage("nope");

        assertEquals("Unknown command: nope", ComponentHelper.convertJsonToPlain(message));
        assertTrue(message.jsonString().contains("\"dark_red\""), message.jsonString());
    }

    @Test
    void unknownCommandInputIsNotParsedAsMiniMessage() {
        ComponentString message = runAndGetMessage("<obf>nope");

        assertEquals("Unknown command: <obf>nope", ComponentHelper.convertJsonToPlain(message));
    }

    @Test
    void unexpectedErrorMessageUsesMiniMessage() {
        ComponentString message = runAndGetMessage("broken value");

        assertEquals("Something went wrong", ComponentHelper.convertJsonToPlain(message));
        assertTrue(message.jsonString().contains("\"dark_red\""), message.jsonString());
        verify(logger).severe(anyString(), any(IllegalStateException.class));
    }

    private ComponentString runAndGetMessage(String command) {
        // The future still completes exceptionally after the handler sent its message
        cloudManager.commandExecutor().executeCommand(player, command).exceptionally(throwable -> null).join();

        List<ComponentString> messages = mockingDetails(player).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("sendMessage"))
                .map(invocation -> invocation.getArgument(0))
                .filter(ComponentString.class::isInstance)
                .map(ComponentString.class::cast)
                .toList();
        assertEquals(1, messages.size(), messages.toString());
        return messages.getFirst();
    }

    private static final class TestCommandManager extends CommandManager<SRCommandSender> {
        private TestCommandManager() {
            super(ExecutionCoordinator.simpleCoordinator(), CommandRegistrationHandler.nullCommandRegistrationHandler());
            // Like the Velocity, Bungee and Paper managers: the caption is sent as plain text
            registerDefaultExceptionHandlers(
                    triplet -> triplet.first().sender().sendMessage(ComponentHelper.convertPlainToJson(
                            triplet.first().formatCaption(triplet.second(), triplet.third()))),
                    pair -> {
                    }
            );
        }

        @Override
        public boolean hasPermission(SRCommandSender sender, String permission) {
            return false;
        }
    }
}
