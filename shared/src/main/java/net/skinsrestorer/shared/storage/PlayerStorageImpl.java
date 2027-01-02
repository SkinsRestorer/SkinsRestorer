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
package net.skinsrestorer.shared.storage;

import ch.jalu.configme.SettingsManager;
import lombok.RequiredArgsConstructor;
import net.skinsrestorer.api.exception.DataRequestException;
import net.skinsrestorer.api.exception.MineSkinException;
import net.skinsrestorer.api.property.MojangSkinDataResult;
import net.skinsrestorer.api.property.SkinIdentifier;
import net.skinsrestorer.api.property.SkinProperty;
import net.skinsrestorer.api.storage.FavouriteEntry;
import net.skinsrestorer.api.storage.HistoryEntry;
import net.skinsrestorer.api.storage.PlayerStorage;
import net.skinsrestorer.shared.config.CommandConfig;
import net.skinsrestorer.shared.config.LoginConfig;
import net.skinsrestorer.shared.config.StorageConfig;
import net.skinsrestorer.shared.connections.RecommendationsState;
import net.skinsrestorer.shared.floodgate.FloodgateUtil;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.storage.adapter.StorageAdapter;
import net.skinsrestorer.shared.storage.model.player.FavouriteData;
import net.skinsrestorer.shared.storage.model.player.HistoryData;
import net.skinsrestorer.shared.storage.model.player.PlayerData;
import net.skinsrestorer.shared.utils.SRHelpers;
import org.jetbrains.annotations.Nullable;

import javax.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public class PlayerStorageImpl implements PlayerStorage {
    private final SettingsManager settings;
    private final SkinStorageImpl skinStorage;
    private final SRLogger logger;
    private final AdapterReference adapterReference;
    private final RecommendationsState recommendationsState;

    @Override
    public Optional<SkinIdentifier> getSkinIdOfPlayer(UUID uuid) {
        try {
            Optional<PlayerData> optional = adapterReference.get().getPlayerData(uuid);

            if (optional.isPresent()) {
                PlayerData playerData = optional.get();
                return Optional.ofNullable(playerData.getSkinIdentifier());
            }
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get skin data of player %s".formatted(uuid), e);
        }

        return Optional.empty();
    }

    @Override
    public void setSkinIdOfPlayer(UUID uuid, SkinIdentifier identifier) {
        saveSkinSelection(uuid, identifier);
    }

    /** Commands need to know whether the change will survive a reconnect. */
    public boolean saveSkinSelection(UUID uuid, @Nullable SkinIdentifier identifier) {
        return adapterReference.get().setPlayerSkin(uuid, identifier);
    }

    public Optional<HistoryEntry> getTopOfHistory(UUID uuid, int skip) {
        int maxHistoryLength = settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH);
        if (skip >= maxHistoryLength) {
            return Optional.empty();
        }

        try {
            List<HistoryData> result = adapterReference.get().getPlayerHistory(uuid, skip, 1);
            return result.isEmpty() ? Optional.empty() : Optional.of(toHistoryEntry(result.getFirst()));
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get skin data of player %s".formatted(uuid), e);
        }

        return Optional.empty();
    }

    @Override
    public int getHistoryCount(UUID uuid) {
        int maxHistoryLength = settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH);
        try {
            return Math.min(adapterReference.get().getPlayerHistoryCount(uuid), maxHistoryLength);
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get history count of player %s".formatted(uuid), e);
        }

        return 0;
    }

    @Override
    public List<HistoryEntry> getHistoryEntries(UUID uuid, int skip, int limit) {
        if (skip < 0 || limit < 0) {
            throw new IllegalArgumentException("skip and limit must not be negative");
        }

        int maxHistoryLength = settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH);
        if (skip >= maxHistoryLength) {
            return List.of();
        }

        int effectiveLimit = Math.min(limit, maxHistoryLength - skip);
        if (effectiveLimit == 0) {
            return List.of();
        }

        try {
            return adapterReference.get().getPlayerHistory(uuid, skip, effectiveLimit).stream()
                    .map(PlayerStorageImpl::toHistoryEntry)
                    .toList();
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get skin data of player %s".formatted(uuid), e);
        }

        return List.of();
    }

    @Override
    public void addHistoryEntry(UUID uuid, SkinIdentifier identifier) {
        int maxHistoryLength = settings.getProperty(CommandConfig.MAX_HISTORY_LENGTH);
        if (maxHistoryLength <= 0) {
            return;
        }

        Optional<HistoryEntry> top = getTopOfHistory(uuid, 0);
        if (top.isPresent() && top.get().getIdentifier().equals(identifier)) {
            // Don't push the same skin to the top of the history
            return;
        }

        // Rows are keyed by (uuid, timestamp), keep timestamps strictly rising for calls within the same second
        long now = SRHelpers.getEpochSecond();
        long timestamp = top.map(entry -> Math.max(now, entry.getTimestamp() + 1)).orElse(now);
        adapterReference.get().addPlayerHistory(uuid, HistoryData.of(timestamp, identifier));
        adapterReference.get().trimPlayerHistory(uuid, maxHistoryLength);
    }

    @Override
    public void removeHistoryEntry(UUID uuid, HistoryEntry entry) {
        adapterReference.get().removePlayerHistory(uuid, entry.getTimestamp());
    }

    @Override
    public Optional<FavouriteEntry> getFavourite(UUID uuid, SkinIdentifier skinIdentifier) {
        int maxFavourites = settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH);
        if (maxFavourites <= 0) {
            return Optional.empty();
        }

        try {
            return adapterReference.get().getPlayerFavourites(uuid, 0, maxFavourites).stream()
                    .filter(data -> data.getSkinIdentifier().equals(skinIdentifier))
                    .findFirst()
                    .map(PlayerStorageImpl::toFavouriteEntry);
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get favourite data of player %s".formatted(uuid), e);
        }

        return Optional.empty();
    }

    @Override
    public int getFavouriteCount(UUID uuid) {
        int maxFavourites = settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH);
        try {
            return Math.min(adapterReference.get().getPlayerFavouriteCount(uuid), maxFavourites);
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get favourite count of player %s".formatted(uuid), e);
        }

        return 0;
    }

    @Override
    public List<FavouriteEntry> getFavouriteEntries(UUID uuid, int skip, int limit) {
        if (skip < 0 || limit < 0) {
            throw new IllegalArgumentException("skip and limit must not be negative");
        }

        int maxFavourites = settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH);
        if (skip >= maxFavourites) {
            return List.of();
        }

        int effectiveLimit = Math.min(limit, maxFavourites - skip);
        if (effectiveLimit == 0) {
            return List.of();
        }

        try {
            return adapterReference.get().getPlayerFavourites(uuid, skip, effectiveLimit).stream()
                    .map(PlayerStorageImpl::toFavouriteEntry)
                    .toList();
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get skin data of player %s".formatted(uuid), e);
        }

        return List.of();
    }

    @Override
    public void addFavourite(UUID uuid, SkinIdentifier skinIdentifier) {
        int maxFavourites = settings.getProperty(CommandConfig.MAX_FAVOURITE_LENGTH);
        if (maxFavourites <= 0) {
            return;
        }

        if (getFavourite(uuid, skinIdentifier).isPresent()) {
            // Don't add the same skin to the favourites again
            return;
        }

        // Rows are keyed by (uuid, timestamp), keep timestamps strictly rising for calls within the same second
        long now = SRHelpers.getEpochSecond();
        long timestamp = getFavouriteEntries(uuid, 0, 1).stream()
                .findFirst()
                .map(entry -> Math.max(now, entry.getTimestamp() + 1))
                .orElse(now);
        adapterReference.get().addPlayerFavourite(uuid, FavouriteData.of(timestamp, skinIdentifier));
        adapterReference.get().trimPlayerFavourites(uuid, maxFavourites);
    }

    @Override
    public void removeFavourite(UUID uuid, SkinIdentifier skinIdentifier) {
        adapterReference.get().removePlayerFavourite(uuid, skinIdentifier);
    }

    @Override
    public void removeSkinIdOfPlayer(UUID uuid) {
        saveSkinSelection(uuid, null);
    }

    public boolean isOfflineModeWarningDismissed(UUID uuid) {
        try {
            return adapterReference.get().getPlayerData(uuid).map(PlayerData::isOfflineModeWarningDismissed).orElse(false);
        } catch (StorageAdapter.StorageException e) {
            logger.severe("Failed to get player data of player %s".formatted(uuid), e);
            return false;
        }
    }

    public boolean setOfflineModeWarningDismissed(UUID uuid, boolean dismissed) {
        return adapterReference.get().setOfflineModeWarningDismissed(uuid, dismissed);
    }

    @Override
    public Optional<SkinProperty> getSkinOfPlayer(UUID uuid) {
        return getSkinIdOfPlayer(uuid).flatMap(skinStorage::getSkinDataByIdentifier);
    }

    @Override
    public Optional<SkinIdentifier> getSkinIdForPlayer(UUID uuid, String playerName, boolean isOnlineMode) throws DataRequestException {
        return getSkinForPlayerResult(uuid, playerName, isOnlineMode, false).map(SkinForResult::identifier);
    }

    @Override
    public Optional<SkinProperty> getSkinForPlayer(UUID uuid, String playerName, boolean isOnlineMode) throws DataRequestException {
        return getSkinForPlayerResult(uuid, playerName, isOnlineMode, true).map(SkinForResult::property);
    }

    private Optional<SkinForResult> getSkinForPlayerResult(UUID uuid, String playerName, boolean isOnlineMode, boolean requireProperty) throws DataRequestException {
        Optional<SkinIdentifier> setSkin = getSkinIdOfPlayer(uuid);

        if (setSkin.isPresent()) {
            if (requireProperty) {
                return setSkin.flatMap(skinStorage::getSkinDataByIdentifier).map(property -> new SkinForResult(setSkin.get(), property));
            } else {
                return Optional.of(new SkinForResult(setSkin.get(), null));
            }
        }

        if (FloodgateUtil.isFloodgateBedrockPlayer(uuid)) {
            logger.debug("Player %s is a Floodgate player, not searching for java skin.".formatted(playerName));
            return Optional.empty();
        }

        if (isOnlineMode && !settings.getProperty(LoginConfig.ALWAYS_APPLY_PREMIUM)) {
            return Optional.empty();
        }

        boolean defaultSkinsEnabled = settings.getProperty(StorageConfig.DEFAULT_SKINS_ENABLED);
        if (defaultSkinsEnabled && settings.getProperty(StorageConfig.DEFAULT_SKINS_PREMIUM)) {
            return getDefaultSkin();
        }

        Optional<MojangSkinDataResult> premiumSkin = skinStorage.getPlayerSkin(playerName, false);

        if (premiumSkin.isPresent()) {
            return premiumSkin.map(result -> new SkinForResult(SkinIdentifier.ofPlayer(result.getUniqueId()), result.getSkinProperty()));
        }

        if (defaultSkinsEnabled) {
            return getDefaultSkin();
        }

        return Optional.empty();
    }

    private Optional<SkinForResult> getDefaultSkin() {
        // return default skin name if user has no custom skin set, or we want to clear to default
        List<String> skins = settings.getProperty(StorageConfig.DEFAULT_SKINS);

        // return player name if there are no default skins set
        if (skins.isEmpty()) {
            return Optional.empty();
        }

        String selectedSkin = skins.size() == 1 ? skins.getFirst() : SRHelpers.getRandomEntry(skins);
        if ("<random>".equalsIgnoreCase(selectedSkin)) {
            var randomRecommendation = recommendationsState.getRandomRecommendation();
            if (randomRecommendation.isPresent()) {
                selectedSkin = SkinStorageImpl.RECOMMENDATION_PREFIX + randomRecommendation.get().getSkinId();
            } else {
                logger.warning("No recommendations available for default skin, please ensure SkinsRestorer can reach the internet.");
                return Optional.empty();
            }
        }

        // If the selected skin is a recommendation, we need to use the findOrCreate method
        try {
            return skinStorage.findOrCreateSkinData(selectedSkin)
                    .map(result -> new SkinForResult(result.getIdentifier(), result.getProperty()));
        } catch (DataRequestException | MineSkinException e) {
            logger.warning("Failed to get default skin data for %s".formatted(selectedSkin), e);
            return Optional.empty();
        }
    }

    private static HistoryEntry toHistoryEntry(HistoryData data) {
        return HistoryEntry.of(data.getSkinIdentifier(), data.getTimestamp());
    }

    private static FavouriteEntry toFavouriteEntry(FavouriteData data) {
        return FavouriteEntry.of(data.getSkinIdentifier(), data.getTimestamp());
    }

    private record SkinForResult(SkinIdentifier identifier, SkinProperty property) {
    }
}
