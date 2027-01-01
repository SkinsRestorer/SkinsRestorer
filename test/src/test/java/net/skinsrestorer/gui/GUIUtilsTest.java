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
package net.skinsrestorer.gui;

import ch.jalu.configme.SettingsManager;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.shared.gui.GUISkinEntry;
import net.skinsrestorer.shared.gui.GUIUtils;
import net.skinsrestorer.shared.gui.PageInfo;
import net.skinsrestorer.shared.gui.PageType;
import net.skinsrestorer.shared.gui.SharedGUI;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.subjects.SRPlayer;
import net.skinsrestorer.shared.subjects.messages.ComponentString;
import net.skinsrestorer.shared.subjects.messages.SkinsRestorerLocale;
import net.skinsrestorer.shared.subjects.permissions.SkinPermissionManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;

class GUIUtilsTest {
    @ParameterizedTest
    @CsvSource({"10,93", "36,93", "36,20", "40,20", "40,93", "72,1", "36,0", "0,93"})
    void everySkinIsShownOnceAndInOrder(int firstTotal, int secondTotal) {
        List<String> expected = Stream.concat(names("first", 0, firstTotal), names("second", 0, secondTotal)).toList();

        List<String> shown = new ArrayList<>();
        PageInfo page;
        int pageNumber = 0;
        do {
            page = getPage(pageNumber++, new TestSource("first", 0, firstTotal), new TestSource("second", 1, secondTotal));
            List<String> pageSkins = skinNames(page);
            assertEquals(Math.min(SharedGUI.HEAD_COUNT_PER_PAGE, expected.size() - shown.size()), pageSkins.size());
            shown.addAll(pageSkins);
            assertEquals(shown.size() < expected.size(), page.hasNext());
        } while (page.hasNext());

        assertEquals(expected, shown);
    }

    @Test
    void unavailableSkinDoesNotAddAnEmptyPage() {
        PageInfo page = getPage(0, new TestSource("history", 0, 5) {
            @Override
            public List<GUIUtils.GUIRawSkinEntry> getGUISkins(int offset, int limit) {
                return super.getGUISkins(offset, limit).subList(1, 5);
            }
        });

        assertEquals(4, page.skinList().size());
        assertFalse(page.hasNext());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 59_652_323, Integer.MAX_VALUE})
    void pageAfterTheLastSkinIsEmpty(int pageNumber) {
        PageInfo page = getPage(pageNumber, new TestSource("first", 0, 1));

        assertEquals(List.of(), page.skinList());
        assertFalse(page.hasNext());
    }

    private static PageInfo getPage(int page, GUIUtils.GUIDataSource... sources) {
        return GUIUtils.getGUIPage(mock(SRPlayer.class), mock(SkinsRestorerLocale.class), mock(SettingsManager.class),
                mock(PlayerStorageImpl.class), mock(SkinPermissionManager.class), page, PageType.MAIN, sources);
    }

    private static List<String> skinNames(PageInfo page) {
        return page.skinList().stream().map(GUISkinEntry::skinIdentifier).map(SkinIdentifier::getIdentifier).toList();
    }

    private static Stream<String> names(String prefix, int from, int to) {
        return IntStream.range(from, to).mapToObj(i -> prefix + i);
    }

    private static class TestSource implements GUIUtils.GUIDataSource {
        private final String prefix;
        private final int index;
        private final int total;

        private TestSource(String prefix, int index, int total) {
            this.prefix = prefix;
            this.index = index;
            this.total = total;
        }

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public PageType getPageType() {
            return PageType.MAIN;
        }

        @Override
        public int getIndex() {
            return index;
        }

        @Override
        public int getTotalSkins() {
            return total;
        }

        @Override
        public List<GUIUtils.GUIRawSkinEntry> getGUISkins(int offset, int limit) {
            // The SQL adapters treat a limit of 0 as no limit
            int end = limit > 0 ? Math.min(total, offset + limit) : total;
            return names(prefix, offset, end)
                    .map(name -> new GUIUtils.GUIRawSkinEntry(SkinIdentifier.ofCustom(name), new ComponentString("\"\""), "", List.of()))
                    .toList();
        }
    }
}
