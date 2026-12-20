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
import net.skinsrestorer.api.connections.MineSkinAPI;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.api.property.SkinType;
import net.skinsrestorer.api.property.SkinVariant;
import net.skinsrestorer.shared.api.SharedSkinApplier;
import net.skinsrestorer.shared.commands.SkinCommand;
import net.skinsrestorer.shared.commands.library.CommandHelpService;
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.shared.config.AdvancedConfig;
import net.skinsrestorer.shared.config.CommandConfig;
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
import net.skinsrestorer.shared.subjects.permissions.SkinPermissionManager;
import net.skinsrestorer.shared.utils.MetricsCounter;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FavouriteCommandTest {
    private static final SkinIdentifier SKIN = SkinIdentifier.of("Notch", SkinVariant.CLASSIC, SkinType.PLAYER);

    private CommandManager<SRCommandSender> cloudManager;
    private SettingsManager settings;
    private PlayerStorageImpl playerStorage;
    private SRPlayer player;

    @BeforeEach
    void setUp() {
        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());

        SkinsRestorerLocale locale = mock(SkinsRestorerLocale.class);
        when(locale.getMessageRequired(any(), any(Message.class))).thenReturn(new ComponentString("{\"text\":\"\"}"));

        settings = mock(SettingsManager.class);
        when(settings.getProperty(AdvancedConfig.PLAYER_HEAD_CHAT_OBJECTS)).thenReturn(false);

        SkinStorageImpl skinStorage = mock(SkinStorageImpl.class);
        when(skinStorage.resolveSkinName(SKIN)).thenReturn(new ComponentString("{\"text\":\"Notch\"}"));

        playerStorage = mock(PlayerStorageImpl.class);
        SRCommandManager srManager = new SRCommandManager(platform, mock(SRLogger.class), locale,
                settings, new AdapterReference(), playerStorage);
        srManager.registerCommand(new SkinCommand(platform, mock(SRPlugin.class), settings,
                skinStorage, playerStorage, locale, mock(SRLogger.class), mock(SharedSkinApplier.class),
                mock(MineSkinAPI.class), srManager, mock(RecommendationsState.class), mock(SkinPermissionManager.class),
                mock(MetricsCounter.class), mock(CommandHelpService.class)));
        cloudManager = srManager.getCommandManager();

        player = player(PermissionRegistry.SKIN_FAVOURITE, PermissionRegistry.BYPASS_COOLDOWN);
        when(playerStorage.getSkinIdOfPlayer(player.getUniqueId())).thenReturn(Optional.of(SKIN));
    }

    @Test
    void favouriteIsStoredWhenEnabled() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(10);

        run("skin favourite");

        verify(playerStorage).addFavourite(any(), any());
        assertEquals(List.of(Message.SUCCESS_SKIN_FAVOURITE), sentMessages());
    }

    @Test
    void favouriteDoesNotClaimSuccessWhenDisabled() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(0);

        run("skin favourite");

        verify(playerStorage, never()).addFavourite(any(), any());
        assertEquals(List.of(Message.ERROR_FAVOURITES_DISABLED), sentMessages());
    }

    @Test
    void favouritesListSaysDisabledWhenDisabled() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(0);

        run("skin favourites");

        verify(playerStorage, never()).getFavouriteEntries(any(), anyInt(), anyInt());
        assertEquals(List.of(Message.ERROR_FAVOURITES_DISABLED), sentMessages());
    }

    @Test
    void emptyFavouritesListUsesFavouritesMessage() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(10);
        when(playerStorage.getFavouriteEntries(player.getUniqueId(), 0, Integer.MAX_VALUE)).thenReturn(List.of());

        run("skin favourites");

        assertEquals(List.of(Message.ERROR_NO_FAVOURITES), sentMessages());
    }

    private void run(String command) {
        cloudManager.commandExecutor().executeCommand(player, command).join();
    }

    private List<Message> sentMessages() {
        return mockingDetails(player).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("sendMessage"))
                .map(invocation -> invocation.getArgument(0))
                .filter(Message.class::isInstance)
                .map(Message.class::cast)
                .toList();
    }

    private static SRPlayer player(PermissionRegistry... permissions) {
        Set<String> granted = Set.of(Arrays.stream(permissions)
                .map(permission -> permission.getPermission().getPermissionString())
                .toArray(String[]::new));
        SRPlayer player = mock(SRPlayer.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Player");
        when(player.hasPermission(any(PermissionRegistry.class))).thenAnswer(invocation ->
                granted.contains(invocation.<PermissionRegistry>getArgument(0).getPermission().getPermissionString()));
        when(player.hasPermission(any(Permission.class))).thenAnswer(invocation ->
                granted.contains(invocation.<Permission>getArgument(0).getPermissionString()));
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
