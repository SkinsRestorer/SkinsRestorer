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
import net.skinsrestorer.api.property.SkinVariant;
import net.skinsrestorer.shared.commands.library.PlayerSelector;
import net.skinsrestorer.shared.commands.library.SRCommandManager;
import net.skinsrestorer.shared.commands.library.annotations.CommandPermission;
import net.skinsrestorer.shared.log.SRLogger;
import net.skinsrestorer.shared.plugin.SRPlatformAdapter;
import net.skinsrestorer.shared.storage.PlayerStorageImpl;
import net.skinsrestorer.shared.storage.adapter.AdapterReference;
import net.skinsrestorer.shared.subjects.SRCommandSender;
import net.skinsrestorer.shared.subjects.SRPlayer;
import net.skinsrestorer.shared.subjects.messages.SkinsRestorerLocale;
import net.skinsrestorer.shared.subjects.permissions.Permission;
import net.skinsrestorer.shared.subjects.permissions.PermissionRegistry;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.incendo.cloud.suggestion.Suggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CommandSuggestionPermissionTest {
    private CommandManager<SRCommandSender> cloudManager;
    private SRPlayer target;

    @BeforeEach
    void setUp() {
        target = player("Target");

        SRPlatformAdapter platform = mock(SRPlatformAdapter.class);
        when(platform.createCommandManager()).thenReturn(new TestCommandManager());
        when(platform.getOnlinePlayers(any())).thenReturn(List.of(target));

        SRCommandManager srManager = new SRCommandManager(platform, mock(SRLogger.class), mock(SkinsRestorerLocale.class),
                mock(SettingsManager.class), new AdapterReference(), mock(PlayerStorageImpl.class));
        srManager.registerCommand(new TestCommand());
        cloudManager = srManager.getCommandManager();
    }

    @Test
    void hidesPlayersWithoutOtherPermission() {
        SRPlayer sender = player("Sender", PermissionRegistry.SKIN_CLEAR, PermissionRegistry.SKIN_SET);

        assertEquals(List.of(), suggest(sender, "test clear "));
        assertEquals(List.of(), suggest(sender, "test someskin "));
        assertEquals(List.of(), suggest(sender, "test set classic "));
    }

    @Test
    void suggestsPlayersWithOtherPermission() {
        SRPlayer sender = player("Sender", PermissionRegistry.SKIN_CLEAR_OTHER, PermissionRegistry.SKIN_SET_OTHER);

        assertEquals(List.of("-all", "-random", "Target"), suggest(sender, "test clear "));
        assertEquals(List.of("-all", "-random", "Target"), suggest(sender, "test someskin "));
        assertEquals(List.of("-all", "-random", "Target"), suggest(sender, "test set classic "));
    }

    @Test
    void keepsSuggestionsForArgumentsSharedWithAllowedCommand() {
        SRPlayer sender = player("Sender", PermissionRegistry.SKIN_SET);

        assertEquals(List.of("classic", "slim"), suggest(sender, "test set "));
    }

    private List<String> suggest(SRCommandSender sender, String input) {
        return cloudManager.suggestionFactory().suggestImmediately(sender, input).list().stream()
                .map(Suggestion::suggestion)
                .sorted()
                .toList();
    }

    private static SRPlayer player(String name, PermissionRegistry... permissions) {
        Set<String> granted = Arrays.stream(permissions)
                .map(permission -> permission.getPermission().getPermissionString())
                .collect(Collectors.toSet());
        SRPlayer player = mock(SRPlayer.class);
        when(player.getName()).thenReturn(name);
        when(player.canSee(any())).thenReturn(true);
        when(player.hasPermission(any(PermissionRegistry.class))).thenAnswer(invocation ->
                granted.contains(invocation.<PermissionRegistry>getArgument(0).getPermission().getPermissionString()));
        when(player.hasPermission(any(Permission.class))).thenAnswer(invocation ->
                granted.contains(invocation.<Permission>getArgument(0).getPermissionString()));
        return player;
    }

    @Command("test")
    public static class TestCommand {
        @Command("clear")
        @CommandPermission(PermissionRegistry.SKIN_CLEAR)
        public void clear(SRPlayer player) {
        }

        @Command("clear <selector>")
        @CommandPermission(PermissionRegistry.SKIN_CLEAR_OTHER)
        public void clearOther(SRCommandSender sender, @Argument("selector") PlayerSelector selector) {
        }

        @Command("<skinName>")
        @CommandPermission(PermissionRegistry.SKIN_SET)
        public void setShort(SRPlayer player, @Argument("skinName") String skinName) {
        }

        @Command("<skinName> <selector>")
        @CommandPermission(PermissionRegistry.SKIN_SET_OTHER)
        public void setShortOther(SRCommandSender sender, @Argument("skinName") String skinName, @Argument("selector") PlayerSelector selector) {
        }

        @Command("set <skinVariant>")
        @CommandPermission(PermissionRegistry.SKIN_SET)
        public void setVariant(SRPlayer player, @Argument("skinVariant") SkinVariant skinVariant) {
        }

        @Command("set <skinVariant> <selector>")
        @CommandPermission(PermissionRegistry.SKIN_SET_OTHER)
        public void setVariantOther(SRCommandSender sender, @Argument("skinVariant") SkinVariant skinVariant, @Argument("selector") PlayerSelector selector) {
        }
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
