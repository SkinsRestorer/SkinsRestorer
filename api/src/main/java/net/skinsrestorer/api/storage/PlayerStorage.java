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

import net.skinsrestorer.api.exception.DataRequestException;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.api.property.SkinProperty;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * This interface is used to store and retrieve skin data for players.
 * <br/>
 * Internally a player is stored by their UUID and is linked to a skin identifier.
 * <br/>
 * Storage operations can perform blocking database I/O, call them outside the main server thread.
 */
public interface PlayerStorage {
    /**
     * Get the linked skin identifier of a player.
     *
     * @param uuid Players UUID
     * @return The skin identifier of the player
     */
    Optional<SkinIdentifier> getSkinIdOfPlayer(UUID uuid);

    /**
     * Links a player to a skin identifier.
     *
     * @param uuid       Players UUID
     * @param identifier Skin identifier to link
     */
    void setSkinIdOfPlayer(UUID uuid, SkinIdentifier identifier);

    /**
     * Removes the link between the player and a skin identifier.
     *
     * @param uuid Players UUID
     */
    void removeSkinIdOfPlayer(UUID uuid);

    /**
     * Calls {@link #getSkinIdOfPlayer(UUID)} and fetches the stored skin property from the skin identifier.
     *
     * @param uuid Players UUID
     * @return The skin property of the player or empty if no identifier is linked or data is missing.
     */
    Optional<SkinProperty> getSkinOfPlayer(UUID uuid);

    /**
     * This method seeks out the skin that would be set on join and returns
     * the property containing all the skin data (Value and Signature).
     * That skin can either be custom set, the premium skin or a default skin.
     * It also executes a skin data update if the saved skin data expired.
     * <p>
     * The isOnlineMode parameter is used to determine whether the player is
     * connected via online mode, so we may skip default skins for that player
     * if configured by the admin.
     *
     * @param uuid         Players UUID
     * @param playerName   Players name
     * @param isOnlineMode Whether the player gets properties from the platform already
     * @return The skin identifier of the skin that would be set on join
     */
    Optional<SkinIdentifier> getSkinIdForPlayer(UUID uuid, String playerName, boolean isOnlineMode) throws DataRequestException;

    /**
     * @see #getSkinIdForPlayer(UUID, String, boolean)
     */
    default Optional<SkinIdentifier> getSkinIdForPlayer(UUID uuid, String playerName) throws DataRequestException {
        return getSkinIdForPlayer(uuid, playerName, false);
    }

    /**
     * @see #getSkinIdForPlayer(UUID, String, boolean)
     */
    Optional<SkinProperty> getSkinForPlayer(UUID uuid, String playerName, boolean isOnlineMode) throws DataRequestException;

    /**
     * @see #getSkinForPlayer(UUID, String, boolean)
     */
    default Optional<SkinProperty> getSkinForPlayer(UUID uuid, String playerName) throws DataRequestException {
        return getSkinForPlayer(uuid, playerName, false);
    }

    /**
     * Returns the amount of skins stored in the history of a player.
     * The result is capped at the configured history length.
     *
     * @param uuid Players UUID
     * @return Amount of history entries, or 0 if the history is disabled or storage lookup fails
     */
    int getHistoryCount(UUID uuid);

    /**
     * Fetches a page of the skin history of a player. The newest entry comes first.
     * The result is capped at the configured history length of the player.
     *
     * @param uuid  Players UUID
     * @param skip  Amount of newest entries to skip, must not be negative
     * @param limit Maximum amount of entries to return, must not be negative
     * @return History entries ordered from newest to oldest, empty if the history is disabled or storage lookup fails
     * @throws IllegalArgumentException If skip or limit is negative
     */
    List<HistoryEntry> getHistoryEntries(UUID uuid, int skip, int limit);

    /**
     * Adds a skin to the top of the history of a player.
     * The timestamp is assigned automatically.
     * <br/>
     * The entry is not added if the history is disabled, or if the newest entry already points to the same skin.
     * Entries beyond the configured history length are removed.
     *
     * @param uuid       Players UUID
     * @param identifier Skin identifier to add to the history
     */
    void addHistoryEntry(UUID uuid, SkinIdentifier identifier);

    /**
     * Removes a history entry of a player.
     *
     * @param uuid  Players UUID
     * @param entry Entry previously returned by {@link #getHistoryEntries(UUID, int, int)}
     */
    void removeHistoryEntry(UUID uuid, HistoryEntry entry);

    /**
     * Returns the stored favourite entry of a player matching the skin identifier.
     *
     * @param uuid       Players UUID
     * @param identifier Skin identifier to search for
     * @return The favourite entry or empty if the skin is not a favourite, favourites are disabled or storage lookup fails
     */
    Optional<FavouriteEntry> getFavourite(UUID uuid, SkinIdentifier identifier);

    /**
     * Returns the amount of favourites of a player.
     * The result is capped at the configured favourite length.
     *
     * @param uuid Players UUID
     * @return Amount of favourite entries, or 0 if favourites are disabled or storage lookup fails
     */
    int getFavouriteCount(UUID uuid);

    /**
     * Fetches a page of the favourite skins of a player. The newest entry comes first.
     * The result is capped at the configured favourite length of the player.
     *
     * @param uuid  Players UUID
     * @param skip  Amount of newest entries to skip, must not be negative
     * @param limit Maximum amount of entries to return, must not be negative
     * @return Favourite entries ordered from newest to oldest, empty if favourites are disabled or storage lookup fails
     * @throws IllegalArgumentException If skip or limit is negative
     */
    List<FavouriteEntry> getFavouriteEntries(UUID uuid, int skip, int limit);

    /**
     * Adds a skin to the favourites of a player.
     * The timestamp is assigned automatically.
     * <br/>
     * The entry is not added if favourites are disabled, or if the skin is already a favourite.
     * Entries beyond the configured favourite length are removed.
     *
     * @param uuid       Players UUID
     * @param identifier Skin identifier to add to the favourites
     */
    void addFavourite(UUID uuid, SkinIdentifier identifier);

    /**
     * Removes a skin from the favourites of a player, if it is a favourite.
     *
     * @param uuid       Players UUID
     * @param identifier Skin identifier to remove from the favourites
     */
    void removeFavourite(UUID uuid, SkinIdentifier identifier);
}
