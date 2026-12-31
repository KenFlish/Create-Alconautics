package dev.alconautics;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class MoonshineItem extends Item {
    public final Drink drink;
    public MoonshineItem(Properties properties,Drink drink) { super(properties); this.drink=drink; }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) { player.startUsingItem(hand); return InteractionResultHolder.consume(player.getItemInHand(hand)); }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity entity) {
        if (!level.isClientSide) {
            if (entity instanceof net.minecraft.server.level.ServerPlayer player)
                net.minecraft.advancements.CriteriaTriggers.CONSUME_ITEM.trigger(player,stack);
            var current=entity.getEffect(Content.COURAGE);
            if (current==null || current.getAmplifier()==0)
                entity.addEffect(new MobEffectInstance(Content.COURAGE,drink.variant().ticks(),0));
            if (BreweryCompat.allowsDrunkenness(entity)) {
                Alcohol.add(entity, 2);
                if (drink.variant().quality() == 1) {
                    entity.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 100, 0));
                }
            }
        }
        if(entity instanceof Player p && p.isCreative()) return stack;
        stack.shrink(1);
        if(stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if(entity instanceof Player p && !p.addItem(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE),false);
        return stack;
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        var p=ctx.getPlayer();
        if(p!=null && ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof BottleBlock) {
            var level=ctx.getLevel();var pos=ctx.getClickedPos();
            if(!BottleBlock.mayUse(level,pos,p,ctx.getClickedFace(),ctx.getItemInHand())) return InteractionResult.FAIL;
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof BottleBE bottles && bottles.addBottle(ctx.getItemInHand())) {
                if(!p.isCreative()) ctx.getItemInHand().shrink(1);BottleBlock.placedSound(level,pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(p==null || !p.isShiftKeyDown()) return InteractionResult.PASS;
        var pos=ctx.getClickedPos().relative(ctx.getClickedFace()); var level=ctx.getLevel();
        if(!level.mayInteract(p,pos) || !p.mayUseItemAt(pos,ctx.getClickedFace(),ctx.getItemInHand()) || !level.getBlockState(pos).canBeReplaced()) return InteractionResult.FAIL;
        BlockState state=Content.BOTTLE.get().defaultBlockState().setValue(BottleBlock.DRINK,Drink.ALL.indexOf(drink)).setValue(BottleBlock.FACING,p.getDirection().getOpposite());
        if(!state.canSurvive(level,pos)) return InteractionResult.FAIL;
        if(!level.isClientSide) { level.setBlockAndUpdate(pos,state); if(level.getBlockEntity(pos) instanceof BottleBE bottles) bottles.placeFirst(ctx.getItemInHand()); if(!p.isCreative()) ctx.getItemInHand().shrink(1);BottleBlock.placedSound(level,pos); }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> out,TooltipFlag flag) {
        out.add(DrinkTooltip.quality("tooltip.alconautics.moonshine_quality",drink.variant().quality()));
        DrinkTooltip.append(drink,out::add,ctx.tickRate());
    }
}
