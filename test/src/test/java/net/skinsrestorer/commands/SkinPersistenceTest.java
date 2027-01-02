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
import ch.jalu.injector.Injector;
import net.skinsrestorer.SRExtension;
import net.skinsrestorer.SettingsHelper;
import net.skinsrestorer.api.SkinsRestorer;
import net.skinsrestorer.api.connections.MineSkinAPI;
import net.skinsrestorer.api.property.InputDataResult;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.api.property.SkinProperty;
import net.skinsrestorer.api.storage.CacheStorage;
import net.skinsrestorer.shared.api.SharedSkinApplier;
import net.skinsrestorer.shared.commands.SRCommand;
import net.skinsrestorer.shared.commands.SkinCommand;
import net.skinsrestorer.shared.commands.library.CommandHelpService;
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.shared.commands.library.SRCommandService;
import net.skinsrestorer.shared.connections.DumpService;
import net.skinsrestorer.shared.connections.RecommendationsState;
import net.skinsrestorer.shared.connections.ServiceCheckerService;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlatformAdapter;
import net.skinsrestorer.shared.plugin.SRPlugin;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.SkinStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.storage.adapter.file.FileAdapter;
import net.skinsrestorer.shared.storage.model.player.HistoryData;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(SRExtension.class)
class SkinPersistenceTest {
    @TempDir
    private Path dataFolder;

    private final UUID id = UUID.randomUUID();
    private final SRPlayer player = mock(SRPlayer.class);
    private final SkinIdentifier initial = SkinIdentifier.ofCustom("custom");
    private final SkinStorageImpl skinStorage = mock(SkinStorageImpl.class);
    @SuppressWarnings("unchecked")
    private final SharedSkinApplier<Object> applier = mock(SharedSkinApplier.class);
    private FileAdapter storage;
    private PlayerStorageImpl players;
    private CommandManager<SRCommandSender> manager;

    @BeforeEach
    void setup(Injector injector) {
        SettingsManager settings = mock(SettingsManager.class);
        SettingsHelper.returnDefaultsForAllProperties(settings);
        injector.register(SettingsManager.class, settings);
        SRPlugin plugin = mock(SRPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        injector.register(SRPlugin.class, plugin);
        storage = injector.getSingleton(FileAdapter.class);
        storage.init();
        AdapterReference reference = new AdapterReference();
        reference.setAdapter(storage);
        SRLogger logger = mock(SRLogger.class);
        RecommendationsState recommendations = mock(RecommendationsState.class);
        players = new PlayerStorageImpl(settings, skinStorage, logger, reference, recommendations);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Player");
        when(player.hasPermission(any(PermissionRegistry.class))).thenReturn(true);
        when(player.hasPermission(any(Permission.class))).thenReturn(true);
        players.setSkinIdOfPlayer(id, initial);
        players.setOfflineModeWarningDismissed(id, true);

        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());
        when(platform.getPlayer(player, id)).thenReturn(Optional.of(player));
        SkinsRestorerLocale locale = mock(SkinsRestorerLocale.class);
        when(locale.getMessageRequired(any(), any(Message.class))).thenReturn(new ComponentString("{\"text\":\"\"}"));
        SRCommandManager commands = new SRCommandManager(platform, logger, locale, settings, reference, players);
        commands.registerCommand(new SkinCommand(platform, plugin, settings, skinStorage, players, locale, logger, applier,
                mock(MineSkinAPI.class), commands, recommendations, mock(SkinPermissionManager.class),
                mock(MetricsCounter.class), mock(CommandHelpService.class)));
        commands.registerCommand(new SRCommand(plugin, platform, mock(ServiceCheckerService.class), players, mock(CacheStorage.class),
                skinStorage, reference, settings, logger, mock(DumpService.class), mock(SkinsRestorer.class), mock(MineSkinAPI.class),
                applier, injector, locale, commands, mock(CommandHelpService.class), mock(SRCommandService.class)));
        manager = commands.getCommandManager();
    }

    private void run(String command) {
        manager.commandExecutor().executeCommand(player, command).join();
    }

    private void failPlayerWrite(String command) {
        try (var ignored = mockStatic(Files.class, call -> {
            if (call.getMethod().getName().equals("writeString") && call.<Path>getArgument(0).getParent().equals(dataFolder.resolve("players"))) {
                throw new IOException("Simulated player write failure");
            }
            return call.callRealMethod();
        })) {
            run(command);
        }
    }

    @Test
    void failedClearKeepsThePreviousSelectionAndAllowsRetry() throws Exception {
        failPlayerWrite("skin clear");
        assertEquals(Optional.of(initial), players.getSkinIdOfPlayer(id));
        assertEquals(List.of(Message.ERROR_GENERIC), messages(player));
        verifyNoInteractions(applier);

        run("skin clear");
        assertEquals(List.of(Message.ERROR_GENERIC, Message.SUCCESS_SKIN_CLEAR), messages(player));
        assertNull(storage.getPlayerData(id).orElseThrow().getSkinIdentifier());
        assertTrue(players.isOfflineModeWarningDismissed(id));
    }

    @Test
    void failedSetDoesNotApplyOrAddToHistory() throws Exception {
        SkinIdentifier next = SkinIdentifier.ofCustom("other");
        when(skinStorage.findOrCreateSkinData("other", null))
                .thenReturn(Optional.of(InputDataResult.of(next, SkinProperty.of("value", "signature"))));

        failPlayerWrite("skin set other");
        assertEquals(List.of(Message.ERROR_GENERIC), messages(player));
        assertEquals(Optional.of(initial), players.getSkinIdOfPlayer(id));
        assertEquals(0, players.getHistoryCount(id));
        verifyNoInteractions(applier);
    }

    @Test
    void failedUndoLeavesBothHistoryEntriesAvailableForRetry() {
        storage.addPlayerHistory(id, HistoryData.of(10, SkinIdentifier.ofCustom("unavailable")));
        storage.addPlayerHistory(id, HistoryData.of(20, initial));
        run("skin undo");

        assertEquals(List.of(Message.NOT_PREMIUM), messages(player));
        assertEquals(2, players.getHistoryCount(id));
        assertEquals(Optional.of(initial), players.getSkinIdOfPlayer(id));
        verifyNoInteractions(applier);
    }

    @Test
    void infoDistinguishesNamesMissingSelectionsAndReadFailures() throws Exception {
        run("sr info player Player");
        run("sr info player " + id);
        players.removeSkinIdOfPlayer(id);
        run("sr info player " + id);
        Files.writeString(dataFolder.resolve("players").resolve(id + ".player"), "{");
        run("sr info player " + id);
        assertEquals(List.of(Message.ADMINCOMMAND_INFO_INVALID_UUID, Message.ADMINCOMMAND_INFO_PLAYER,
                Message.ADMINCOMMAND_INFO_NO_SET_SKIN, Message.ERROR_GENERIC), messages(player).stream()
                .filter(key -> key != Message.DIVIDER && key != Message.ADMINCOMMAND_INFO_CHECKING)
                .toList());
    }

    private static List<Message> messages(SRPlayer player) {
        return mockingDetails(player).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("sendMessage"))
                .map(invocation -> invocation.getArgument(0))
                .filter(Message.class::isInstance)
                .map(Message.class::cast)
                .toList();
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
