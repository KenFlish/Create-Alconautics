package dev.alconautics;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class TinctureItem extends Item {
    public final Tincture kind;
    public TinctureItem(Properties properties,Tincture kind) { super(properties);this.kind=kind; }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) { player.startUsingItem(hand);return InteractionResultHolder.consume(player.getItemInHand(hand)); }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected) {
        if (level.isClientSide) return;
        var data=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY);
        if (!data.contains(TinctureAge.BORN) || level.getGameTime()%20==Math.floorMod(entity.getId()+slot,20)) {
            TinctureAge.update(stack,level);
        }
    }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity entity) {
        if(!level.isClientSide) {
            if (entity instanceof net.minecraft.server.level.ServerPlayer player)
                net.minecraft.advancements.CriteriaTriggers.CONSUME_ITEM.trigger(player,stack);
            TinctureAge.update(stack,level);
            if (kind==Tincture.DANDELION) entity.removeEffect(Content.SHRINK);
            if (kind==Tincture.BERRY) entity.removeEffect(Content.GROW);
            entity.addEffect(new MobEffectInstance(kind.effect(),TinctureAge.duration(stack,kind),TinctureAge.amplifier(stack)));
            if (BreweryCompat.allowsDrunkenness(entity)) Alcohol.add(entity,kind==Tincture.HERBAL?3:1);
        }
        if(entity instanceof Player player && player.isCreative()) return stack;
        stack.shrink(1);
        if(stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if(entity instanceof Player player && !player.addItem(new ItemStack(Items.GLASS_BOTTLE))) player.drop(new ItemStack(Items.GLASS_BOTTLE),false);
        return stack;
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        var player=ctx.getPlayer();var level=ctx.getLevel();var clicked=ctx.getClickedPos();
        if(player==null) return InteractionResult.PASS;
        if(level.getBlockState(clicked).getBlock() instanceof BottleBlock) {
            if(!BottleBlock.mayUse(level,clicked,player,ctx.getClickedFace(),ctx.getItemInHand())) return InteractionResult.FAIL;
            if(!level.isClientSide && level.getBlockEntity(clicked) instanceof BottleBE bottles && bottles.addBottle(ctx.getItemInHand())) {
                if(!player.isCreative()) ctx.getItemInHand().shrink(1);BottleBlock.placedSound(level,clicked);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(!player.isShiftKeyDown()) return InteractionResult.PASS;
        var pos=clicked.relative(ctx.getClickedFace());
        if(!BottleBlock.mayUse(level,pos,player,ctx.getClickedFace(),ctx.getItemInHand()) || !level.getBlockState(pos).canBeReplaced()) return InteractionResult.FAIL;
        if(!level.isClientSide) {
            level.setBlockAndUpdate(pos,Content.TINCTURE_BOTTLES.get().defaultBlockState().setValue(BottleBlock.FACING,player.getDirection().getOpposite()));
            if(level.getBlockEntity(pos) instanceof BottleBE bottles) bottles.placeFirst(ctx.getItemInHand());
            if(!player.isCreative()) ctx.getItemInHand().shrink(1);BottleBlock.placedSound(level,pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> out,TooltipFlag flag) {
        int years=TinctureAge.years(stack);
        out.add(Component.translatable("tooltip.alconautics."+kind.id()+"_description")
            .withStyle(net.minecraft.ChatFormatting.GRAY,net.minecraft.ChatFormatting.ITALIC));
        out.add(Component.empty());
        out.add(DrinkTooltip.quality("tooltip.alconautics.tincture_quality",TinctureAge.quality(stack)));
        out.add(DrinkTooltip.effect(new MobEffectInstance(kind.effect(),TinctureAge.duration(stack,kind),TinctureAge.amplifier(stack)),context.tickRate()));
        out.add(Component.empty());
        out.add(Component.translatable("tooltip.alconautics.tincture_age",years).withStyle(net.minecraft.ChatFormatting.WHITE));
        out.add(Component.empty());
        int days=TinctureAge.daysUntilNextLevel(stack);
        out.add((days<0?Component.translatable("tooltip.alconautics.tincture_duration_limit")
            :Component.translatable("tooltip.alconautics.tincture_next_duration",days)).withStyle(net.minecraft.ChatFormatting.GREEN));
    }
}
