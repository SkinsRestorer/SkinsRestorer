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
import net.skinsrestorer.shared.storage.adapter.file.FileAdapter;
import net.skinsrestorer.shared.storage.model.player.FavouriteData;
import net.skinsrestorer.shared.storage.model.player.HistoryData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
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

    private FileAdapter createAdapter(Injector injector) {
        injector.register(SettingsManager.class, settingsManager);
        SRPlugin plugin = mock(SRPlugin.class);
        when(plugin.getDataFolder()).thenReturn(tempDir);
        injector.register(SRPlugin.class, plugin);

        return injector.getSingleton(FileAdapter.class);
    }
}
