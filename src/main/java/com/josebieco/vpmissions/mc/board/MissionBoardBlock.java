package com.josebieco.vpmissions.mc.board;

import com.josebieco.vpmissions.mc.service.IssuerInteractions;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The mission board. Placed like a sign: on a wall (FACE=wall, back against the block behind it) or standing on the
 * floor (FACE=floor). FACING is the direction the front (the papers) looks at. Right-click opens the board's offers.
 */
public class MissionBoardBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<AttachFace> FACE = EnumProperty.create("face", AttachFace.class, AttachFace.FLOOR, AttachFace.WALL);

    /** Shapes are given for FACING=north and rotated. Wall: 2px panel against the block behind it (south). Floor: centred panel. */
    private static final Map<Direction, VoxelShape> WALL_SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 14, 16, 16, 16));
    private static final Map<Direction, VoxelShape> FLOOR_SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 7, 16, 16, 9));

    public MissionBoardBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACE, AttachFace.FLOOR).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MissionBoardBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(FACE) == AttachFace.WALL ? WALL_SHAPES : FLOOR_SHAPES).get(state.getValue(FACING));
    }

    /**
     * Clicking the side of a block hangs the board on it; clicking a top face stands it on the floor facing the
     * player; otherwise the first wall in the looking directions is tried.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        LevelReader level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction clicked = ctx.getClickedFace();
        if (clicked.getAxis().isHorizontal()) {
            BlockState wall = wall(clicked);
            if (wall.canSurvive(level, pos)) return wall;
        }
        BlockState floor = defaultBlockState().setValue(FACE, AttachFace.FLOOR)
                .setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        if (floor.canSurvive(level, pos)) return floor;
        for (Direction looking : ctx.getNearestLookingDirections()) {
            if (!looking.getAxis().isHorizontal()) continue;
            BlockState wall = wall(looking.getOpposite());
            if (wall.canSurvive(level, pos)) return wall;
        }
        return null;
    }

    private BlockState wall(Direction facing) {
        return defaultBlockState().setValue(FACE, AttachFace.WALL).setValue(FACING, facing);
    }

    /** The neighbour the board leans on: the block below (floor) or the block behind it (wall). */
    private static Direction support(BlockState state) {
        return state.getValue(FACE) == AttachFace.WALL ? state.getValue(FACING).getOpposite() : Direction.DOWN;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.relative(support(state))).isSolid();
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState,
                                     RandomSource random) {
        return directionToNeighbour == support(state) && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            IssuerInteractions.openBoard(serverPlayer, serverLevel, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
