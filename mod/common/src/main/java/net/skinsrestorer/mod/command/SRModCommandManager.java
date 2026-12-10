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

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.skinsrestorer.shared.subjects.SRCommandSender;
import net.skinsrestorer.shared.subjects.permissions.Permission;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.SenderMapper;
import org.incendo.cloud.SenderMapperHolder;
import org.incendo.cloud.brigadier.BrigadierManagerHolder;
import org.incendo.cloud.brigadier.CloudBrigadierCommand;
import org.incendo.cloud.brigadier.CloudBrigadierManager;
import org.incendo.cloud.brigadier.suggestion.TooltipSuggestion;
import org.incendo.cloud.brigadier.util.BrigadierUtil;
import org.incendo.cloud.component.CommandComponent;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;
import org.incendo.cloud.suggestion.SuggestionFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cloud command manager for the mod platforms.
 * It replaces cloud-fabric and cloud-neoforge, which SkinsRestorer only used to register commands.
 * The loader calls {@link #registerCommands(CommandDispatcher)} each time it builds a command dispatcher.
 */
public final class SRModCommandManager extends CommandManager<SRCommandSender>
        implements BrigadierManagerHolder<SRCommandSender, CommandSourceStack>,
        SenderMapperHolder<CommandSourceStack, SRCommandSender> {
    private final SenderMapper<CommandSourceStack, SRCommandSender> senderMapper;
    private final CloudBrigadierManager<SRCommandSender, CommandSourceStack> brigadierManager;
    private final SuggestionFactory<SRCommandSender, ? extends TooltipSuggestion> suggestionFactory;
    private final Set<Command<SRCommandSender>> commands;

    public SRModCommandManager(ExecutionCoordinator<SRCommandSender> executionCoordinator,
                               SenderMapper<CommandSourceStack, SRCommandSender> senderMapper) {
        this(executionCoordinator, senderMapper, ConcurrentHashMap.newKeySet());
    }

    private SRModCommandManager(ExecutionCoordinator<SRCommandSender> executionCoordinator,
                                SenderMapper<CommandSourceStack, SRCommandSender> senderMapper,
                                Set<Command<SRCommandSender>> commands) {
        super(executionCoordinator, (CommandRegistrationHandler<SRCommandSender>) commands::add);
        this.senderMapper = senderMapper;
        this.commands = commands;
        this.suggestionFactory = super.suggestionFactory().mapped(TooltipSuggestion::tooltipSuggestion);
        this.brigadierManager = new CloudBrigadierManager<>(this, senderMapper);
    }

    /**
     * Adds all registered commands and their aliases to the root of the dispatcher.
     */
    public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        RootCommandNode<CommandSourceStack> root = dispatcher.getRoot();
        for (Command<SRCommandSender> command : commands) {
            CommandComponent<SRCommandSender> component = command.rootComponent();
            CommandNode<CommandSourceStack> node = CommandNodeConverter.convert(brigadierManager.literalBrigadierNodeFactory().createNode(
                    component.name(),
                    command,
                    new CloudBrigadierCommand<>(this, brigadierManager)
            ));

            root.addChild(node);
            for (String alias : component.alternativeAliases()) {
                root.addChild(BrigadierUtil.buildRedirect(alias, node));
            }
        }
    }

    @Override
    public boolean hasPermission(SRCommandSender sender, String permission) {
        return permission.isEmpty() || sender.hasPermission(Permission.of(permission));
    }

    @Override
    public SenderMapper<CommandSourceStack, SRCommandSender> senderMapper() {
        return senderMapper;
    }

    @Override
    public SuggestionFactory<SRCommandSender, ? extends TooltipSuggestion> suggestionFactory() {
        return suggestionFactory;
    }

    @Override
    public boolean hasBrigadierManager() {
        return true;
    }

    @Override
    public CloudBrigadierManager<SRCommandSender, CommandSourceStack> brigadierManager() {
        return brigadierManager;
    }
}
