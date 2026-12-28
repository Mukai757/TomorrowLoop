package cn.mukai.utline;

import cn.mukai.underneathtime.*;
import cn.mukai.underneathtime.Registry;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import static cn.mukai.underneathtime.TimeLedger.*;

public final class Signal extends BaseEntityBlock {
    public Signal(){super(Registry.metal().strength(5,32).lightLevel(s->11).noOcclusion());}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Platform(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
        return l.isClientSide?null:createTickerHelper(type,RingLine.PLATFORM.get(),Platform::tick);
    }
    @Override public InteractionResult use(BlockState state,Level l,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && l.getBlockEntity(pos) instanceof Platform platform){
            if(!playing(p)||!isActive(p))tell(p,"请在生存模式下签约后操作。");
            else if(p.isShiftKeyDown())DeskWire.open(p,4);
            else platform.use(p,p.getMainHandItem());
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving){
        if(!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Platform platform)platform.eject();
        super.onRemove(state,level,pos,next,moving);
    }
}
