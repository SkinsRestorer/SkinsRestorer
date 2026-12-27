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
import net.skinsrestorer.shared.commands.SkinCommand;
import net.skinsrestorer.shared.commands.library.CommandHelpService;
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.api.connections.MineSkinAPI;
import net.skinsrestorer.shared.connections.RecommendationsState;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlatformAdapter;
import net.skinsrestorer.shared.plugin.SRPlugin;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.SkinStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.subjects.SRCommandSender;
import net.skinsrestorer.shared.subjects.SRPlayer;
import net.skinsrestorer.shared.subjects.messages.ComponentString;
import net.skinsrestorer.shared.subjects.messages.Message;
import net.skinsrestorer.shared.subjects.messages.SkinsRestorerLocale;
import net.skinsrestorer.shared.subjects.permissions.Permission;
import net.skinsrestorer.shared.subjects.permissions.PermissionRegistry;
import net.skinsrestorer.shared.utils.MetricsCounter;
import net.skinsrestorer.shared.api.SharedSkinApplier;
import net.skinsrestorer.shared.subjects.permissions.SkinPermissionManager;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.incendo.cloud.suggestion.Suggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OfflineModeWarningDismissTest {
    private static final String IGNORE_COMMAND = "skin notification ignore-cracked-client";

    private CommandManager<SRCommandSender> cloudManager;
    private PlayerStorageImpl playerStorage;

    @BeforeEach
    void setUp() {
        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());

        SkinsRestorerLocale locale = mock(SkinsRestorerLocale.class);
        when(locale.getMessageRequired(any(), any(Message.class))).thenReturn(new ComponentString("{\"text\":\"\"}"));

        playerStorage = mock(PlayerStorageImpl.class);
        SRCommandManager srManager = new SRCommandManager(platform, mock(SRLogger.class), locale,
                mock(SettingsManager.class), new AdapterReference(), playerStorage);
        srManager.registerCommand(new SkinCommand(platform, mock(SRPlugin.class), mock(SettingsManager.class),
                mock(SkinStorageImpl.class), playerStorage, locale, mock(SRLogger.class), mock(SharedSkinApplier.class),
                mock(MineSkinAPI.class), srManager, mock(RecommendationsState.class), mock(SkinPermissionManager.class),
                mock(MetricsCounter.class), mock(CommandHelpService.class)));
        cloudManager = srManager.getCommandManager();
    }

    @Test
    void failedSaveDoesNotClaimTheWarningWasDismissed() {
        SRPlayer player = playerWithoutPermissions();
        cloudManager.commandExecutor().executeCommand(player, IGNORE_COMMAND).join();

        verify(player).sendMessage(Message.ERROR_GENERIC);
        verify(player, never()).sendMessage(Message.SUCCESS_OFFLINE_MODE_SKIN_WARNING_IGNORED);
    }

    @Test
    void playerWithoutPermissionsCanDismissWarning() {
        SRPlayer player = playerWithoutPermissions();
        when(playerStorage.setOfflineModeWarningDismissed(player.getUniqueId(), true)).thenReturn(true);

        cloudManager.commandExecutor().executeCommand(player, IGNORE_COMMAND).join();

        verify(playerStorage).setOfflineModeWarningDismissed(player.getUniqueId(), true);
        verify(player).sendMessage(Message.SUCCESS_OFFLINE_MODE_SKIN_WARNING_IGNORED);
    }

    @Test
    void dismissingAgainStillConfirms() {
        SRPlayer player = playerWithoutPermissions();
        when(playerStorage.isOfflineModeWarningDismissed(player.getUniqueId())).thenReturn(true);

        // Cloud still completes the future with the handled exception
        cloudManager.commandExecutor().executeCommand(player, IGNORE_COMMAND).exceptionally(throwable -> null).join();

        verify(player).sendMessage(Message.SUCCESS_OFFLINE_MODE_SKIN_WARNING_IGNORED);
        verify(playerStorage, never()).setOfflineModeWarningDismissed(any(), anyBoolean());
    }

    @Test
    void suggestsCommandOnlyUntilDismissed() {
        SRPlayer player = playerWithoutPermissions();

        assertEquals(List.of("ignore-cracked-client"), suggest(player, "skin notification "));

        when(playerStorage.isOfflineModeWarningDismissed(player.getUniqueId())).thenReturn(true);

        assertEquals(List.of(), suggest(player, "skin notification "));
        assertEquals(List.of(), suggest(player, "skin "));
    }

    private List<String> suggest(SRCommandSender sender, String input) {
        return cloudManager.suggestionFactory().suggestImmediately(sender, input).list().stream()
                .map(Suggestion::suggestion)
                .toList();
    }

    private static SRPlayer playerWithoutPermissions() {
        SRPlayer player = mock(SRPlayer.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.hasPermission(any(PermissionRegistry.class))).thenReturn(false);
        when(player.hasPermission(any(Permission.class))).thenReturn(false);
        return player;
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
