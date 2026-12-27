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
package net.skinsrestorer.adapter;

import ch.jalu.configme.SettingsManager;
import ch.jalu.injector.Injector;
import net.skinsrestorer.SRExtension;
import net.skinsrestorer.SettingsHelper;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.shared.plugin.SRPlugin;
import net.skinsrestorer.shared.storage.adapter.StorageAdapter;
import net.skinsrestorer.shared.storage.adapter.file.FileAdapter;
import net.skinsrestorer.shared.storage.model.player.FavouriteData;
import net.skinsrestorer.shared.storage.model.player.HistoryData;
import net.skinsrestorer.shared.storage.model.player.PlayerData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SRExtension.class})
class FileAdapterTest {
    @TempDir
    private Path tempDir;
    @Mock(strictness = Mock.Strictness.LENIENT)
    private SettingsManager settingsManager;

    @BeforeEach
    void setup() {
        SettingsHelper.returnDefaultsForAllProperties(settingsManager);
    }

    @Test
    void load(Injector injector) {
        assertDoesNotThrow(() -> {
            FileAdapter adapter = createAdapter(injector);
            adapter.init();

            AdapterHelper.testAdapter(adapter);
        });
    }

    @Test
    void concurrentUpdatesKeepAllPlayerData(Injector injector) throws Exception {
        FileAdapter adapter = createAdapter(injector);
        UUID playerId = UUID.randomUUID();
        int threads = 8;
        int updatesPerThread = 25;

        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int thread = 0; thread < threads; thread++) {
                int firstId = thread * updatesPerThread;
                futures.add(executor.submit(() -> {
                    for (int id = firstId; id < firstId + updatesPerThread; id++) {
                        SkinIdentifier skin = SkinIdentifier.ofCustom("skin" + id);
                        adapter.addPlayerFavourite(playerId, FavouriteData.of(id, skin));
                        adapter.addPlayerHistory(playerId, HistoryData.of(id, skin));
                        adapter.getPlayerData(playerId); // Throws if the file is only partially written
                    }
                    return null;
                }));
            }

            for (Future<?> future : futures) {
                future.get();
            }
        }

        assertEquals(threads * updatesPerThread, adapter.getPlayerFavouriteCount(playerId));
        assertEquals(threads * updatesPerThread, adapter.getPlayerHistoryCount(playerId));
    }

    @Test
    void olderPlayerFileKeepsSkinAndGainsHistory(Injector injector) throws Exception {
        FileAdapter adapter = createAdapter(injector);
        UUID id = UUID.randomUUID();
        Path playerFile = tempDir.resolve("players").resolve(id + ".player");
        Files.writeString(playerFile, """
                {"uniqueId":"%s","dataVersion":1,"skinIdentifier":{"identifier":"first","type":"CUSTOM"}}
                """.strip().formatted(id));
        SkinIdentifier skin = SkinIdentifier.ofCustom("first");
        assertEquals(PlayerData.of(id, skin), adapter.getPlayerData(id).orElseThrow());

        adapter.addPlayerHistory(id, HistoryData.of(20, skin));
        adapter.addPlayerFavourite(id, FavouriteData.of(10, skin));
        assertTrue(adapter.setOfflineModeWarningDismissed(id, true));
        assertEquals(1, adapter.getPlayerHistoryCount(id));
        assertEquals(1, adapter.getPlayerFavouriteCount(id));
        assertEquals(PlayerData.of(id, skin, true), adapter.getPlayerData(id).orElseThrow());
    }

    @Test
    void unreadablePlayerFileSurvivesUpdates(Injector injector) throws IOException {
        FileAdapter adapter = createAdapter(injector);
        UUID id = UUID.randomUUID();
        Path playerFile = tempDir.resolve("players").resolve(id + ".player");
        SkinIdentifier skin = SkinIdentifier.ofCustom("second");

        for (String invalid : List.of("{\"history\":[", "", "null", "{\"uniqueId\":\"" + UUID.randomUUID() + "\"}")) {
            Files.writeString(playerFile, invalid);
            adapter.addPlayerFavourite(id, FavouriteData.of(1, skin));
            adapter.addPlayerHistory(id, HistoryData.of(2, skin));
            assertFalse(adapter.setPlayerSkin(id, skin));
            assertFalse(adapter.setOfflineModeWarningDismissed(id, true));
            assertEquals(invalid, Files.readString(playerFile));
        }
    }

    @Test
    void migrationKeepsLegacySelectionUntilItCanSaveTheNewRecord(Injector injector) throws Exception {
        FileAdapter adapter = createAdapter(injector);
        UUID id = UUID.randomUUID();
        Path oldFile = Files.createDirectories(tempDir.resolve("legacy/players")).resolve("player.legacyplayer");
        String original = """
                {"playerName":"player","skinName":"lobby","dataVersion":1}
                """;
        Files.writeString(oldFile, original);
        Path current = Files.createDirectories(tempDir.resolve("players")).resolve(id + ".player");
        Files.writeString(current, "{");

        assertThrows(StorageAdapter.StorageException.class, () -> adapter.migrateLegacyPlayer("player", id));
        assertEquals(original, Files.readString(oldFile));
        assertEquals("{", Files.readString(current));

        Files.writeString(current, "{\"uniqueId\":\"" + id + "\",\"offlineModeWarningDismissed\":true}");
        adapter.migrateLegacyPlayer("player", id);
        PlayerData migrated = adapter.getPlayerData(id).orElseThrow();
        assertEquals("lobby", migrated.getSkinIdentifier().getIdentifier());
        assertTrue(migrated.isOfflineModeWarningDismissed());
        assertTrue(adapter.getLegacyPlayerData("player").isEmpty());
    }

    @Test
    void interruptedSavePreservesLastPlayerFile(Injector injector) throws Exception {
        FileAdapter adapter = createAdapter(injector);
        UUID id = UUID.randomUUID();
        Path folder = tempDir.resolve("players");
        Path playerFile = folder.resolve(id + ".player");
        PlayerData original = PlayerData.of(id, SkinIdentifier.ofCustom("first"), true);
        assertTrue(adapter.setPlayerSkin(id, original.getSkinIdentifier()));
        assertTrue(adapter.setOfflineModeWarningDismissed(id, true));
        String saved = Files.readString(playerFile);
        AtomicBoolean interrupted = new AtomicBoolean();
        try (var ignored = mockStatic(Files.class, call -> {
            if (call.getMethod().getName().equals("writeString")) {
                Files.write(call.<Path>getArgument(0), new byte[]{'{'});
                interrupted.set(true);
                throw new IOException("Interrupted after the first byte");
            }

            return call.callRealMethod();
        })) {
            adapter.addPlayerHistory(id, HistoryData.of(1, SkinIdentifier.ofCustom("second")));
        }

        assertTrue(interrupted.get());
        assertEquals(saved, Files.readString(playerFile));
        assertEquals(original, adapter.getPlayerData(id).orElseThrow());
        try (var paths = Files.list(folder)) {
            assertEquals(List.of(playerFile), paths.toList());
        }
        adapter.addPlayerHistory(id, HistoryData.of(2, SkinIdentifier.ofCustom("third")));
        assertEquals(1, adapter.getPlayerHistoryCount(id));
    }

    private FileAdapter createAdapter(Injector injector) {
        injector.register(SettingsManager.class, settingsManager);
        SRPlugin plugin = mock(SRPlugin.class);
        when(plugin.getDataFolder()).thenReturn(tempDir);
        injector.register(SRPlugin.class, plugin);

        return injector.getSingleton(FileAdapter.class);
    }
}
