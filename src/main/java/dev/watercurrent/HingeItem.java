package dev.watercurrent;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Right-click one block, then another, to join them. Sneak and right-click to remove. */
public class HingeItem extends Item {
    private final boolean ball;

    public HingeItem(boolean ball, Properties properties) {
        super(properties);
        this.ball = ball;
    }

    /** Runs before the block's own action, so levers, chests and assemblers do not swallow the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            Hinges.click(level, player, context, ball);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
