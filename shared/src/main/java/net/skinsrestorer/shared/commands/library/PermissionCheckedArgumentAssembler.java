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
package net.skinsrestorer.shared.commands.library;

import io.leangen.geantyref.TypeToken;
import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.annotations.SyntaxFragment;
import org.incendo.cloud.annotations.assembler.ArgumentAssembler;
import org.incendo.cloud.annotations.descriptor.ArgumentDescriptor;
import org.incendo.cloud.component.CommandComponent;
import org.incendo.cloud.component.DefaultValue;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.internal.CommandNode;
import org.incendo.cloud.parser.ArgumentParser;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Cloud checks permissions for literal suggestions, but not for argument suggestions.
 * For example, {@code /skin clear <selector>} suggested players to senders that can only use {@code /skin clear}.
 * This assembler makes every annotated argument suggest values only to senders that can run
 * at least one command that uses the argument.
 */
@RequiredArgsConstructor
public class PermissionCheckedArgumentAssembler<C> implements ArgumentAssembler<C> {
    private final CommandManager<C> commandManager;
    private final ArgumentAssembler<C> delegate;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public @NonNull CommandComponent<C> assembleArgument(@NonNull SyntaxFragment syntaxFragment, @NonNull ArgumentDescriptor descriptor) {
        CommandComponent<C> component = delegate.assembleArgument(syntaxFragment, descriptor);
        CommandComponent.Builder<C, Object> builder = CommandComponent.<C, Object>builder()
                .commandManager(commandManager)
                .name(component.name())
                .valueType((TypeToken<Object>) component.valueType())
                .parser((ArgumentParser<C, Object>) component.parser())
                .required(component.required())
                .description(component.description())
                .suggestionProvider(new PermissionCheckedSuggestionProvider(component.suggestionProvider()))
                .preprocessors(component.preprocessors());
        if (component.hasDefaultValue()) {
            builder.defaultValue((DefaultValue) component.defaultValue());
        }

        return builder.build();
    }

    @RequiredArgsConstructor
    private class PermissionCheckedSuggestionProvider implements SuggestionProvider<C> {
        private final SuggestionProvider<C> delegate;

        @Override
        public @NonNull CompletableFuture<? extends @NonNull Iterable<? extends @NonNull Suggestion>> suggestionsFuture(
                @NonNull CommandContext<C> context, @NonNull CommandInput input) {
            if (!canUseArgument(context.sender())) {
                return CompletableFuture.completedFuture(List.of());
            }

            return delegate.suggestionsFuture(context, input);
        }

        private boolean canUseArgument(C sender) {
            // Cloud merges equal arguments of different commands into one node, so check every command below it
            return findNode(commandManager.commandTree().rootNode())
                    .map(node -> commandsThrough(node)
                            .anyMatch(command -> commandManager.testPermission(sender, command.commandPermission()).allowed()))
                    .orElse(true);
        }

        private Optional<CommandNode<C>> findNode(CommandNode<C> node) {
            if (node.component() != null && node.component().suggestionProvider() == this) {
                return Optional.of(node);
            }

            for (CommandNode<C> child : node.children()) {
                Optional<CommandNode<C>> found = findNode(child);
                if (found.isPresent()) {
                    return found;
                }
            }

            return Optional.empty();
        }

        private Stream<Command<C>> commandsThrough(CommandNode<C> node) {
            Stream<Command<C>> own = node.command() == null ? Stream.empty() : Stream.of(node.command());
            return Stream.concat(own, node.children().stream().flatMap(this::commandsThrough));
        }
    }
}
