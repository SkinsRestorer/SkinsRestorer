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
package net.skinsrestorer.mod.mixin;

import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandBox;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.skinsrestorer.mod.command.CommandRequirement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/**
 * Lets the command tree keep cloud's permission checks, similar to how Paper keeps plugin requirements.
 * Without this, Minecraft rejects every requirement that is not one of its own permission checks.
 */
@Mixin(CommandBox.class)
public class CommandBoxMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "convertNodePermissionCheck", at = @At("HEAD"), cancellable = true)
    private static <T extends PermissionSetSupplier> void skinsrestorer$convertCommandRequirement(
            Predicate<? extends PermissionSetSupplier> predicate,
            CallbackInfoReturnable<Predicate<T>> cir) {
        if (predicate instanceof CommandRequirement requirement) {
            cir.setReturnValue(requirement.forContext());
        } else if (predicate instanceof CommandRequirement.ContextCheck<?> check) {
            // NeoForge converts nodes that were already converted
            cir.setReturnValue((Predicate<T>) check);
        }
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "canNodeRun", at = @At("HEAD"), cancellable = true)
    private static void skinsrestorer$checkCommandRequirement(
            CommandNode<? extends PermissionSetSupplier> node,
            PermissionSetSupplier context,
            CallbackInfoReturnable<Boolean> cir) {
        if (node.getRequirement() instanceof CommandRequirement.ContextCheck<?> check) {
            cir.setReturnValue(((CommandRequirement.ContextCheck<PermissionSetSupplier>) check).test(context));
        }
    }
}
