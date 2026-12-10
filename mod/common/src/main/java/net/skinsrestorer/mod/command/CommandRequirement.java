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
package net.skinsrestorer.mod.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;

import java.util.function.Predicate;

/**
 * Marks the permission check that cloud puts on a command node.
 * Minecraft 26.4 only accepts its own permission checks in the command tree,
 * so {@code CommandBoxMixin} converts this one with {@link #forContext()}.
 */
public record CommandRequirement(Predicate<CommandSourceStack> predicate) implements Predicate<CommandSourceStack> {
    @Override
    public boolean test(CommandSourceStack source) {
        return predicate.test(source);
    }

    /**
     * Creates the check that Minecraft uses when it builds the command list and suggestions for a player.
     */
    public <T extends PermissionSetSupplier> ContextCheck<T> forContext() {
        return new ContextCheck<>(predicate);
    }

    /**
     * Checks the requirement against a command tree context. Contexts without a player pass,
     * because cloud checks the permission again before it runs the command.
     */
    public record ContextCheck<T extends PermissionSetSupplier>(Predicate<CommandSourceStack> predicate)
            implements Predicate<T> {
        @Override
        public boolean test(T context) {
            return !(context instanceof SuggestionContext suggestionContext)
                    || !(suggestionContext.entity() instanceof ServerPlayer player)
                    || predicate.test(player.createCommandSourceStack());
        }
    }
}
