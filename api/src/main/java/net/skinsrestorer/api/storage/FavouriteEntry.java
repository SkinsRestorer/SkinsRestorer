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
package net.skinsrestorer.api.storage;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.skinsrestorer.api.property.SkinIdentifier;

/**
 * Entry of a player's favourite skins.
 * <br/>
 * A favourite entry links the skin identifier to the unix timestamp (in seconds)
 * at which the skin was added to the favourites.
 */
@Getter
@RequiredArgsConstructor(staticName = "of")
public class FavouriteEntry {
    private final SkinIdentifier identifier;
    private final long timestamp;
}
