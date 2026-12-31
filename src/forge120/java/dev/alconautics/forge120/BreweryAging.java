package dev.alconautics.forge120;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Brewery 2.0's eight barrel blocks have no block entity. Keep one inventory per complete barrel. */
@Mod.EventBusSubscriber(modid = Alconautics.ID)
public final class BreweryAging extends SavedData {
    private static final String[] PARTS = {"barrel_main", "barrel_main_head", "barrel_right", "barrel_head_right"};
    private static final int CAPACITY = 4;
    private final Map<BlockPos, Batch> barrels = new HashMap<>();
    private record Bottle(ItemStack stack, long insertedAt) {}
    private record Batch(Direction facing, List<Bottle> bottles) {}
    private record Barrel(BlockPos base, Direction facing) {
        BlockPos corner(int index) {
            BlockPos pos = (index & 1) == 0 ? base : base.relative(facing.getOpposite());
            return (index & 2) == 0 ? pos : pos.relative(facing.getCounterClockWise());
        }

        boolean loaded(Level level) {
            for (int i = 0; i < PARTS.length; i++) if (!level.hasChunkAt(corner(i))) return false;
            return true;
        }

        boolean complete(Level level) {
            for (int i = 0; i < PARTS.length; i++) {
                BlockPos lower = corner(i);
                if (!matches(level.getBlockState(lower), i, DoubleBlockHalf.LOWER)
                    || !matches(level.getBlockState(lower.above()), i, DoubleBlockHalf.UPPER)) return false;
            }
            return true;
        }

        private boolean matches(BlockState state, int index, DoubleBlockHalf half) {
            return part(state) == index && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == half;
        }
    }

    static BreweryAging get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BreweryAging::load, BreweryAging::new, "alconautics_brewery_aging");
    }

    private static int part(BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null || !id.getNamespace().equals("brewery") || !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
            || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return -1;
        for (int i = 0; i < PARTS.length; i++) if (PARTS[i].equals(id.getPath())) return i;
        return -1;
    }

    private static Barrel locate(BlockPos pos, BlockState state) {
        int part = part(state);
        if (part < 0) return null;
        Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) pos = pos.below();
        if ((part & 1) != 0) pos = pos.relative(direction);
        if ((part & 2) != 0) pos = pos.relative(direction.getClockWise());
        return new Barrel(pos, direction);
    }

    private static Barrel find(Level level, BlockPos pos) {
        Barrel barrel = locate(pos, level.getBlockState(pos));
        return barrel != null && barrel.loaded(level) && barrel.complete(level) ? barrel : null;
    }

    public static void detach(ServerLevel level, BlockPos pos, BlockState oldState) {
        Barrel barrel = locate(pos, oldState);
        if (barrel == null) return;
        var aging = get(level);
        Batch batch = aging.barrels.remove(barrel.base());
        if (batch != null) {
            drop(level, barrel.base(), batch);
            aging.setDirty();
        }
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !ModList.get().isLoaded("brewery")) return;
        ItemStack held = event.getItemStack();
        if (!held.isEmpty() && !canAge(held)) return;
        if (event.getEntity().isSpectator()) return;
        Level level = event.getLevel();
        Barrel barrel = find(level, event.getPos());
        if (barrel == null || !level.mayInteract(event.getEntity(), event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(level instanceof ServerLevel server)) return;
        BreweryAging aging = get(server);
        var player = event.getEntity();
        if (held.isEmpty()) {
            if (player.isShiftKeyDown()) {
                player.displayClientMessage(aging.status(barrel, server), true);
                return;
            }
            ItemStack output = aging.take(barrel, server);
            if (output.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.alconautics.brewery_empty"), true);
                return;
            }
            if (!player.addItem(output)) player.drop(output, false);
            server.playSound(null, event.getPos(), SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, .6f, .95f);
        } else {
            if (aging.insert(barrel, held, server)) {
                if (!player.isCreative()) held.shrink(1);
                server.playSound(null, event.getPos(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, .6f, .95f);
            }
            player.displayClientMessage(aging.status(barrel, server), true);
        }
    }

    private static boolean canAge(ItemStack stack) {
        return stack.getItem() instanceof TinctureBottle || BarrelAging.maturedItem(stack) != null;
    }

    static boolean insert(ServerLevel level, BlockPos anyPart, ItemStack stack) {
        Barrel barrel = find(level, anyPart);
        return barrel != null && get(level).insert(barrel, stack, level);
    }

    static ItemStack take(ServerLevel level, BlockPos anyPart) {
        Barrel barrel = find(level, anyPart);
        return barrel == null ? ItemStack.EMPTY : get(level).take(barrel, level);
    }

    private boolean insert(Barrel barrel, ItemStack stack, ServerLevel level) {
        if (!canAge(stack)) return false;
        Batch batch = batch(barrel, level);
        if (batch == null) {
            batch = new Batch(barrel.facing(), new ArrayList<>());
            barrels.put(barrel.base(), batch);
        }
        if (batch.bottles().size() >= CAPACITY) return false;
        ItemStack copy = stack.copyWithCount(1);
        TinctureBottle.updateAge(copy, level);
        batch.bottles().add(new Bottle(copy, level.getGameTime()));
        setDirty();
        return true;
    }

    ItemStack take(BlockPos pos, ServerLevel level) {
        Barrel barrel = find(level, pos);
        return barrel == null ? ItemStack.EMPTY : take(barrel, level);
    }

    private ItemStack take(Barrel barrel, ServerLevel level) {
        Batch batch = batch(barrel, level);
        if (batch == null) return ItemStack.EMPTY;
        Bottle bottle = batch.bottles().remove(0);
        if (batch.bottles().isEmpty()) barrels.remove(barrel.base());
        setDirty();
        return result(bottle, level);
    }

    private Batch batch(Barrel barrel, ServerLevel level) {
        Batch batch = barrels.get(barrel.base());
        if (batch != null && batch.facing() != barrel.facing()) {
            barrels.remove(barrel.base());
            drop(level, barrel.base(), batch);
            setDirty();
            return null;
        }
        return batch;
    }

    private Component status(Barrel barrel, ServerLevel level) {
        Batch batch = batch(barrel, level);
        if (batch == null) return Component.translatable("message.alconautics.brewery_empty");
        Bottle bottle = batch.bottles().get(0);
        long elapsed = level.getGameTime() - bottle.insertedAt();
        int percent = (int) (Math.min(BarrelAging.AGING_TICKS, Math.max(0L, elapsed)) * 100 / BarrelAging.AGING_TICKS);
        var first = result(bottle, level);
        return Component.translatable("message.alconautics.brewery_aging", batch.bottles().size(), CAPACITY,
            first.getHoverName(), percent);
    }

    private static ItemStack result(Bottle bottle, ServerLevel level) {
        var stack = bottle.stack().copy();
        long elapsed = Math.max(0, level.getGameTime() - bottle.insertedAt());
        if (stack.getItem() instanceof TinctureBottle) {
            TinctureBottle.ageInBrewery(stack, level, elapsed);
            return stack;
        }
        var matured = BarrelAging.maturedItem(stack);
        if (matured == null || elapsed < BarrelAging.AGING_TICKS) return stack;
        var aged = new ItemStack(matured);
        if (stack.hasTag()) aged.setTag(stack.getTag().copy());
        return aged;
    }

    private static void drop(ServerLevel level, BlockPos pos, Batch batch) {
        for (Bottle bottle : batch.bottles()) Block.popResource(level, pos, result(bottle, level));
    }

    @SubscribeEvent
    public static void verifyBarrels(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || level.getGameTime() % 20 != 0 || !ModList.get().isLoaded("brewery")) return;
        get(level).prune(level);
    }

    void prune(ServerLevel level) {
        var entries = barrels.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Barrel barrel = new Barrel(entry.getKey(), entry.getValue().facing());
            if (!barrel.loaded(level) || barrel.complete(level)) continue;
            drop(level, barrel.base(), entry.getValue());
            entries.remove();
            setDirty();
        }
    }

    static BreweryAging load(CompoundTag tag) {
        BreweryAging data = new BreweryAging();
        for (Tag row : tag.getList("Barrels", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) row;
            Direction direction = Direction.byName(entry.getString("Facing"));
            if (direction == null || !direction.getAxis().isHorizontal()) continue;
            List<Bottle> bottles = new ArrayList<>();
            for (Tag value : entry.getList("Bottles", Tag.TAG_COMPOUND)) {
                var bottle = (CompoundTag) value;
                ItemStack stack = ItemStack.of(bottle.getCompound("Item"));
                if (!stack.isEmpty() && bottles.size() < CAPACITY) bottles.add(new Bottle(stack, bottle.getLong("Inserted")));
            }
            if (!bottles.isEmpty()) data.barrels.put(BlockPos.of(entry.getLong("Position")), new Batch(direction, bottles));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag contents = new ListTag();
        barrels.forEach((pos, batch) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Position", pos.asLong());
            entry.putString("Facing", batch.facing().getName());
            ListTag bottles = new ListTag();
            for (Bottle bottle : batch.bottles()) {
                CompoundTag item = new CompoundTag();
                item.putLong("Inserted", bottle.insertedAt());
                item.put("Item", bottle.stack().save(new CompoundTag()));
                bottles.add(item);
            }
            entry.put("Bottles", bottles);
            contents.add(entry);
        });
        tag.put("Barrels", contents);
        return tag;
    }
}
