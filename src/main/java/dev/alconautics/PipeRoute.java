package dev.alconautics;

import java.util.*;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Validates a bounded serial route, then supplies real Create pipe pressure. */
public record PipeRoute(List<Node> nodes, CoolerBE cooler, DryBE dry, String error) {
    public record Node(BlockPos pos, Direction incoming, Direction outgoing) {}
    private static final Direction[] SIDES=Direction.values();
    public boolean valid() { return error.isEmpty(); }
    private static boolean isPipe(net.minecraft.world.level.block.state.BlockState state) {
        return state.getBlock() instanceof FluidPipeBlock || state.getBlock() instanceof GlassFluidPipeBlock;
    }
    static boolean isStraightConnection(net.minecraft.world.level.block.state.BlockState state,Direction.Axis axis) {
        var straight=com.simibubi.create.content.fluids.FluidPropagator.getStraightPipeAxis(state);
        return straight==axis || state.getBlock() instanceof FluidPipeBlock
            && state.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(Direction.get(Direction.AxisDirection.POSITIVE,axis)))
            && state.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(Direction.get(Direction.AxisDirection.NEGATIVE,axis)));
    }
    private static boolean networkPart(net.minecraft.world.level.block.state.BlockState state) {
        return isPipe(state) || state.is(Content.DRY.get()) && state.getValue(DryChamberBlock.INLINE);
    }
    public static boolean isPipe(Level l, BlockPos p) { return isPipe(l.getBlockState(p)); }
    public static boolean wet(Level l, BlockPos p) {
        if (!l.hasChunkAt(p)) return false;
        var state=l.getBlockState(p);
        return isPipe(state) && state.hasProperty(BlockStateProperties.WATERLOGGED)
            && state.getValue(BlockStateProperties.WATERLOGGED);
    }
    public static PipeRoute scan(Level level, BlockPos head) {
        var state=level.getBlockState(head);
        Direction outlet=null;
        for (Direction side:SIDES) {
            if (state.is(Content.TOWER.get())?!TowerBlock.isSteamPort(state,side):!MachineBlock.isHeadOutlet(state,side)) continue;
            BlockPos pos=head.relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var pipe=level.getBlockState(pos);
            if (!networkPart(pipe)) continue;
            if (!allows(level,pos,pipe,side.getOpposite())) continue;
            if (outlet!=null) return bad(List.of(),"branch");
            outlet=side;
        }
        return outlet==null?bad(List.of(),"route"):scanFrom(level,head,outlet);
    }
    private static PipeRoute scanFrom(Level level, BlockPos head, Direction outlet) {
        var nodes = new ArrayList<Node>(); var visited = new HashSet<BlockPos>();
        BlockPos current = head.relative(outlet), previous = head; DryBE dry = null;
        int range=Config.PIPE_RANGE.get();
        for (int count=0; count<range; count++) {
            if (!level.hasChunkAt(current) || !visited.add(current)) return bad(nodes,"route");
            var state=level.getBlockState(current);
            if (!networkPart(state)) return bad(nodes,"route");
            var below=level.getBlockEntity(current.below());
            DryBE tap=below instanceof DryBE jar && !jar.getBlockState().getValue(DryChamberBlock.INLINE)?jar:null;
            Direction incoming = direction(current,previous), outgoing = null;
            if (!allows(level,current,state,incoming)) return bad(nodes,"route");
            for (Direction d:SIDES) {
                if (d == incoming || !allows(level,current,state,d)) continue;
                if(d==Direction.DOWN && tap!=null) continue;
                if (outgoing != null) return bad(nodes,"branch");
                outgoing = d;
            }
            if (outgoing == null) return bad(nodes,"route");
            DryBE chamber=level.getBlockEntity(current) instanceof DryBE jar?jar:
                incoming!=Direction.DOWN && outgoing!=Direction.DOWN?tap:null;
            if (chamber!=null) {
                if (dry!=null) return bad(nodes,"dry_count");
                dry=chamber;
            }
            nodes.add(new Node(current.immutable(),incoming,outgoing));
            BlockPos next = current.relative(outgoing);
            if (!level.hasChunkAt(next)) return bad(nodes,"route");
            if (level.isEmptyBlock(next)) return new PipeRoute(List.copyOf(nodes),null,dry,"");
            var target=level.getBlockEntity(next);
            if (target instanceof CoilBE coil) {
                var base=CoilBlock.isInlet(coil.getBlockState(),outgoing.getOpposite())?coil.bottom():null;
                if (base!=null) return new PipeRoute(List.copyOf(nodes),base,dry,"");
                return bad(nodes,"route");
            }
            if (target instanceof CoolerBE cooler && outgoing == Direction.DOWN) {
                if (nodes.size()<2 || !wet(level,current) || !wet(level,nodes.get(nodes.size()-2).pos())) return bad(nodes,"wet_pipes");
                return new PipeRoute(List.copyOf(nodes),cooler,dry,"");
            }
            previous=current; current=next;
        }
        return bad(nodes,"range");
    }
    private static boolean allows(Level level,BlockPos pos,net.minecraft.world.level.block.state.BlockState state,Direction side) {
        if (state.getBlock() instanceof DryChamberBlock chamber) return chamber.getAxis(state)==side.getAxis();
        var behaviour=BlockEntityBehaviour.get(level,pos,FluidTransportBehaviour.TYPE);
        return behaviour!=null && behaviour.canHaveFlowToward(state,side);
    }
    private static Direction direction(BlockPos a, BlockPos b) { return Direction.fromDelta(b.getX()-a.getX(),b.getY()-a.getY(),b.getZ()-a.getZ()); }
    private static PipeRoute bad(List<Node> nodes,String error) { return new PipeRoute(List.copyOf(nodes),null,null,error); }
    public void pressure(Level level, float amount) {
        for (Node node:nodes) {
            if (!level.hasChunkAt(node.pos())) continue;
            FluidTransportBehaviour b = BlockEntityBehaviour.get(level,node.pos(),FluidTransportBehaviour.TYPE);
            if (b == null) continue;
            if (amount == 0) { b.wipePressure(); continue; }
            // Set rather than add: repeated upkeep must never accumulate pressure.
            var in=b.getConnection(node.incoming());
            var out=b.getConnection(node.outgoing());
            if(in==null || out==null) continue;
            if(in.getPressure().get(true)==amount && in.getPressure().get(false)==0f
                && out.getPressure().get(false)==amount && out.getPressure().get(true)==0f) continue;
            in.getPressure().set(true,amount); in.getPressure().set(false,0f);
            out.getPressure().set(false,amount); out.getPressure().set(true,0f);
            b.blockEntity.sendData();
        }
    }
}
