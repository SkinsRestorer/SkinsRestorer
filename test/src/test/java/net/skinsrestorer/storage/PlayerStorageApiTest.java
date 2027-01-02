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
package net.skinsrestorer.storage;

import ch.jalu.configme.SettingsManager;
import ch.jalu.injector.Injector;
import net.skinsrestorer.SRExtension;
import net.skinsrestorer.SettingsHelper;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.api.storage.FavouriteEntry;
import net.skinsrestorer.api.storage.HistoryEntry;
import net.skinsrestorer.api.storage.PlayerStorage;
import net.skinsrestorer.shared.config.CommandConfig;
import net.skinsrestorer.shared.connections.RecommendationsState;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlugin;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.SkinStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.storage.adapter.file.FileAdapter;
import net.skinsrestorer.shared.storage.model.player.FavouriteData;
import net.skinsrestorer.shared.storage.model.player.HistoryData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(SRExtension.class)
class PlayerStorageApiTest {
    @TempDir
    private Path dataFolder;

    private final UUID id = UUID.randomUUID();
    private final SkinIdentifier first = SkinIdentifier.ofCustom("first");
    private final SkinIdentifier second = SkinIdentifier.ofCustom("second");
    private final SkinIdentifier third = SkinIdentifier.ofCustom("third");
    private SettingsManager settings;
    private FileAdapter storage;
    private PlayerStorage players;

    @BeforeEach
    void setup(Injector injector) {
        settings = mock(SettingsManager.class);
        SettingsHelper.returnDefaultsForAllProperties(settings);
        injector.register(SettingsManager.class, settings);
        SRPlugin plugin = mock(SRPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        injector.register(SRPlugin.class, plugin);
        storage = injector.getSingleton(FileAdapter.class);
        storage.init();
        AdapterReference reference = new AdapterReference();
        reference.setAdapter(storage);
        players = new PlayerStorageImpl(settings, mock(SkinStorageImpl.class), mock(SRLogger.class), reference,
                mock(RecommendationsState.class));
    }

    @Test
    void addHistoryEntryStoresNewestFirstAndSkipsDuplicateTop() {
        players.addHistoryEntry(id, first);
        players.addHistoryEntry(id, second);
        players.addHistoryEntry(id, second);

        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(2, entries.size());
        assertEquals(second, entries.get(0).getIdentifier());
        assertEquals(first, entries.get(1).getIdentifier());
        assertTrue(entries.get(0).getTimestamp() >= entries.get(1).getTimestamp());
        assertEquals(2, players.getHistoryCount(id));
    }

    @Test
    void addHistoryEntryAllowsReAddingPreviousSkin() {
        players.addHistoryEntry(id, first);
        players.addHistoryEntry(id, second);
        players.addHistoryEntry(id, first);

        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(3, entries.size());
        assertEquals(first, entries.get(0).getIdentifier());
        assertEquals(second, entries.get(1).getIdentifier());
        assertEquals(first, entries.get(2).getIdentifier());
    }

    @Test
    void rapidHistoryAddsKeepStrictlyIncreasingTimestamps() {
        players.addHistoryEntry(id, first);
        players.addHistoryEntry(id, second);
        players.addHistoryEntry(id, third);

        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(3, entries.size());
        assertTrue(entries.get(0).getTimestamp() > entries.get(1).getTimestamp());
        assertTrue(entries.get(1).getTimestamp() > entries.get(2).getTimestamp());
    }

    @Test
    void historyDisabledWhenMaxLengthIsZero() {
        when(settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH)).thenReturn(0);
        players.addHistoryEntry(id, first);

        assertEquals(0, players.getHistoryCount(id));
        assertTrue(players.getHistoryEntries(id, 0, Integer.MAX_VALUE).isEmpty());
    }

    @Test
    void historyIsTrimmedToConfiguredLength() {
        when(settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH)).thenReturn(2);
        players.addHistoryEntry(id, first);
        players.addHistoryEntry(id, second);
        players.addHistoryEntry(id, third);

        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(2, entries.size());
        assertEquals(third, entries.get(0).getIdentifier());
        assertEquals(second, entries.get(1).getIdentifier());
        assertEquals(2, players.getHistoryCount(id));
    }

    @Test
    void historyEntriesRespectSkipAndLimit() {
        storage.addPlayerHistory(id, HistoryData.of(10, first));
        storage.addPlayerHistory(id, HistoryData.of(20, second));
        storage.addPlayerHistory(id, HistoryData.of(30, third));

        List<HistoryEntry> page = players.getHistoryEntries(id, 1, 1);
        assertEquals(1, page.size());
        assertEquals(second, page.get(0).getIdentifier());
        assertEquals(20, page.get(0).getTimestamp());

        assertTrue(players.getHistoryEntries(id, 0, 0).isEmpty());
        assertTrue(players.getHistoryEntries(id, 100, 10).isEmpty());
        assertTrue(players.getHistoryEntries(id, 0, Integer.MAX_VALUE).get(0).getIdentifier().equals(third));
    }

    @Test
    void historyEntriesRejectNegativeSkipOrLimit() {
        assertThrows(IllegalArgumentException.class, () -> players.getHistoryEntries(id, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> players.getHistoryEntries(id, 0, -1));
    }

    @Test
    void historyCountIsCappedByConfiguredLength() {
        storage.addPlayerHistory(id, HistoryData.of(10, first));
        storage.addPlayerHistory(id, HistoryData.of(20, second));
        when(settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH)).thenReturn(1);

        assertEquals(1, players.getHistoryCount(id));
        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(1, entries.size());
        assertEquals(second, entries.get(0).getIdentifier());
    }

    @Test
    void removeHistoryEntryRemovesOnlyMatchingTimestamp() {
        storage.addPlayerHistory(id, HistoryData.of(10, first));
        storage.addPlayerHistory(id, HistoryData.of(20, second));

        List<HistoryEntry> entries = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        players.removeHistoryEntry(id, entries.get(0));

        List<HistoryEntry> remaining = players.getHistoryEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(1, remaining.size());
        assertEquals(first, remaining.get(0).getIdentifier());
        assertEquals(10, remaining.get(0).getTimestamp());
    }

    @Test
    void favouriteLifecycleAddsDeduplicatesAndRemoves() {
        players.addFavourite(id, first);
        players.addFavourite(id, first);
        players.addFavourite(id, second);

        assertEquals(2, players.getFavouriteCount(id));
        Optional<FavouriteEntry> favourite = players.getFavourite(id, first);
        assertTrue(favourite.isPresent());
        assertEquals(first, favourite.get().getIdentifier());
        assertTrue(favourite.get().getTimestamp() > 0);
        assertTrue(players.getFavourite(id, third).isEmpty());

        List<FavouriteEntry> entries = players.getFavouriteEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(2, entries.size());
        assertEquals(second, entries.get(0).getIdentifier());
        assertNotEquals(entries.get(0).getTimestamp(), entries.get(1).getTimestamp());

        players.removeFavourite(id, first);
        assertEquals(1, players.getFavouriteCount(id));
        assertTrue(players.getFavourite(id, first).isEmpty());
        assertEquals(second, players.getFavouriteEntries(id, 0, Integer.MAX_VALUE).get(0).getIdentifier());
    }

    @Test
    void favouritesDisabledWhenMaxLengthIsZero() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(0);
        players.addFavourite(id, first);

        assertEquals(0, players.getFavouriteCount(id));
        assertTrue(players.getFavourite(id, first).isEmpty());
        assertTrue(players.getFavouriteEntries(id, 0, Integer.MAX_VALUE).isEmpty());
    }

    @Test
    void favouritesAreTrimmedAndCappedByConfiguredLength() {
        when(settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH)).thenReturn(2);
        players.addFavourite(id, first);
        players.addFavourite(id, second);
        players.addFavourite(id, third);

        List<FavouriteEntry> entries = players.getFavouriteEntries(id, 0, Integer.MAX_VALUE);
        assertEquals(2, entries.size());
        assertEquals(third, entries.get(0).getIdentifier());
        assertEquals(second, entries.get(1).getIdentifier());
        assertEquals(2, players.getFavouriteCount(id));
    }

    @Test
    void favouriteEntriesRespectSkipLimitAndRejectNegativeArguments() {
        storage.addPlayerFavourite(id, FavouriteData.of(10, first));
        storage.addPlayerFavourite(id, FavouriteData.of(20, second));

        List<FavouriteEntry> page = players.getFavouriteEntries(id, 1, 1);
        assertEquals(1, page.size());
        assertEquals(first, page.get(0).getIdentifier());
        assertTrue(players.getFavouriteEntries(id, 10, 1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> players.getFavouriteEntries(id, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> players.getFavouriteEntries(id, 0, -1));
    }
}
