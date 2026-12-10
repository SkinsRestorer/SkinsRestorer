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

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.LongArgument;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.concurrent.CompletableFuture;

/**
 * Converts the Brigadier tree that cloud builds into one that Minecraft 26.4 and newer accept.
 * Minecraft requires its own types for arguments, suggestions and requirements, so that it can
 * send the tree to clients and run it in other contexts.
 */
final class CommandNodeConverter {
    private CommandNodeConverter() {
    }

    static CommandNode<CommandSourceStack> convert(CommandNode<CommandSourceStack> node) {
        ArgumentBuilder<CommandSourceStack, ?> builder = switch (node) {
            case LiteralCommandNode<CommandSourceStack> literal -> LiteralArgumentBuilder.literal(literal.getLiteral());
            case ArgumentCommandNode<CommandSourceStack, ?> argument -> convertArgument(argument);
            default -> throw new IllegalArgumentException("Unsupported command node: " + node);
        };

        // CommandBoxMixin converts this into a check Minecraft accepts
        builder.requires(new CommandRequirement(node.getRequirement()));
        builder.executes(node.getCommand());
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            builder.then(convert(child));
        }

        return builder.build();
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ?> convertArgument(ArgumentCommandNode<CommandSourceStack, ?> node) {
        RequiredArgumentBuilder<CommandSourceStack, ?> builder = RequiredArgumentBuilder.argument(node.getName(), convertType(node.getType()));
        SuggestionProvider<CommandSourceStack> suggestions = node.getCustomSuggestions();
        if (suggestions != null) {
            builder.suggests(new ServerSuggestion(suggestions).toBrigadier());
        }

        return builder;
    }

    private static ArgumentType<?> convertType(ArgumentType<?> type) {
        return switch (type) {
            case SerializableArgument.BrigadierWrapper<?> wrapper -> wrapper;
            case StringArgumentType string -> switch (string.getType()) {
                case SINGLE_WORD -> StringArgument.word();
                case QUOTABLE_PHRASE -> StringArgument.string();
                case GREEDY_PHRASE -> StringArgument.greedyString();
            };
            case BoolArgumentType ignored -> BooleanArgument.bool();
            case IntegerArgumentType integer -> IntegerArgument.integer(integer.getMinimum(), integer.getMaximum());
            case LongArgumentType longType -> LongArgument.longArg(longType.getMinimum(), longType.getMaximum());
            case FloatArgumentType floatType -> FloatArgument.floatArg(floatType.getMinimum(), floatType.getMaximum());
            case DoubleArgumentType doubleType -> DoubleArgument.doubleArg(doubleType.getMinimum(), doubleType.getMaximum());
            default -> throw new IllegalArgumentException("Unsupported argument type: " + type);
        };
    }

    /**
     * Runs cloud's suggestions on the server. The client asks the server for them while the player types.
     */
    private record ServerSuggestion(SuggestionProvider<CommandSourceStack> provider) implements ServerOnlyCustomSuggestion {
        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public CompletableFuture<Suggestions> generate(MinecraftServer server,
                                                       CommandContext<? extends SuggestionContext> context,
                                                       SuggestionsBuilder builder) throws CommandSyntaxException {
            CommandSourceStack source = context.getSource().entity() instanceof ServerPlayer player
                    ? player.createCommandSourceStack()
                    : server.createCommandSourceStack();

            // Brigadier contexts only differ by their source type after erasure
            CommandContext<CommandSourceStack> sourceContext = ((CommandContext) context).copyFor(source);
            return provider.getSuggestions(sourceContext, builder);
        }
    }
}
