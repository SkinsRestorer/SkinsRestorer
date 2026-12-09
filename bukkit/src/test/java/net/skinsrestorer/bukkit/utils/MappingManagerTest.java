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
package net.skinsrestorer.bukkit.utils;

import net.skinsrestorer.bukkit.mappings.IMapping;
import net.skinsrestorer.viaversion.ViaRefreshProvider;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MappingManagerTest {
    private static final String SHARED_HASH = "e8ece90188c951d866bd2fffc52c803e";
    private static final TestMapping PAPER_26_1 = new TestMapping(Set.of("26.1+", "26.2+", "26.3+"), Set.of(), Set.of());
    private static final TestMapping SPIGOT_26_1 = new TestMapping(Set.of(), Set.of(SHARED_HASH), Set.of("26.2+", "26.3+"));
    private static final TestMapping PAPER_26_4 = new TestMapping(Set.of("26.4+"), Set.of(), Set.of());
    private static final TestMapping SPIGOT_26_4 = new TestMapping(Set.of(), Set.of(), Set.of("26.4+"));
    private static final List<IMapping> MAPPINGS = List.of(PAPER_26_1, SPIGOT_26_1, PAPER_26_4, SPIGOT_26_4);

    @Test
    void spigotApiVersionWinsOverSharedMappingsHash() {
        assertEquals(Optional.of(SPIGOT_26_4),
                MappingManager.getMapping(MAPPINGS, Optional.of("26.4"), Optional.of(SHARED_HASH), Optional.empty()));
    }

    @Test
    void mappingsHashIsUsedWhenNoVersionIdMatches() {
        assertEquals(Optional.of(SPIGOT_26_1),
                MappingManager.getMapping(MAPPINGS, Optional.of("26.1"), Optional.of(SHARED_HASH), Optional.empty()));
    }

    @Test
    void paperMinecraftVersionIdSelectsPaperMapping() {
        assertEquals(Optional.of(PAPER_26_4),
                MappingManager.getMapping(MAPPINGS, Optional.of("26.4"), Optional.empty(), Optional.of("26.4.1")));
        assertEquals(Optional.of(PAPER_26_1),
                MappingManager.getMapping(MAPPINGS, Optional.empty(), Optional.empty(), Optional.of("26.3")));
    }

    @Test
    void unknownVersionHasNoMapping() {
        assertEquals(Optional.empty(),
                MappingManager.getMapping(MAPPINGS, Optional.of("26.5"), Optional.of("unknown"), Optional.of("26.5")));
        assertEquals(Optional.empty(),
                MappingManager.getMapping(MAPPINGS, Optional.empty(), Optional.empty(), Optional.empty()));
    }

    private record TestMapping(Set<String> paperVersionIds, Set<String> spigotMappingVersions,
                               Set<String> spigotApiVersions) implements IMapping {
        @Override
        public void accept(Player player, ViaRefreshProvider viaFunction) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void resendInfoPackets(Player toResend, Player toSendTo) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Set<String> getPaperMinecraftVersionIds() {
            return paperVersionIds;
        }

        @Override
        public Set<String> getSpigotMappingVersions() {
            return spigotMappingVersions;
        }

        @Override
        public Set<String> getSpigotApiVersions() {
            return spigotApiVersions;
        }
    }
}
