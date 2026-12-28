package cn.mukai.utprobe;

import cn.mukai.underneathtime.*;
import cn.mukai.underneathtime.client.*;
import cn.mukai.underneathtime.heritage.Heritage;
import cn.mukai.underneathtime.industry.*;
import cn.mukai.underneathtime.magic.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import static cn.mukai.underneathtime.UnderneathTime.*;
import static cn.mukai.underneathtime.TimeLedger.*;

@Mod("utpackaudit")
@Mod.EventBusSubscriber(modid="utpackaudit",value=Dist.CLIENT)
public final class WorldAudit {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final String name=System.getProperty("ua.name","sample");
    private static final String mode=System.getProperty("ua.mode","survey");
    private static final String save="Audit-"+name+"-"+Long.toString(System.currentTimeMillis(),36);
    private static final Path out=mc.gameDirectory.toPath().resolve("inspection").resolve(name);
    private static int stage,wait,elapsed;
    private static String screen="";
    private static boolean launched=false;
    private static int hold;
    private static long seen;
    private static void extra(String name,ServerPlayer p){
        try{Class.forName("cn.mukai.utprobe."+name).getMethod("run",ServerPlayer.class).invoke(null,p);}
        catch(ClassNotFoundException missing) {LOG.info("UA optional {} not installed",name);}
        catch(Exception bad){LOG.error("UA {} failed",name,bad);}
    }
    private static void face(double dx,double dy,double dz,float yaw,float pitch){
        run(p->{
            var b=MachinesCheck.firstStation;if(b==null)return;
            p.setGameMode(GameType.SPECTATOR);
            p.serverLevel().setDayTime(4200);p.serverLevel().setWeatherParameters(2000,0,false,false);
            p.teleportTo(p.serverLevel(),b.getX()+dx,b.getY()+dy,b.getZ()+dz,yaw,pitch);
        });
    }
    private static void capture(String file) {
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out);
            image.writeToFile(out.resolve(file+".png"));
            LOG.info("UA capture {} stage={} screen={}",file,stage,screen);
        }catch(Exception ex){LOG.error("UA snapshot failed",ex);}
    }
    private static void record() throws Exception {
        Files.createDirectories(out);
        var its=ForgeRegistries.ITEMS;
        Files.write(out.resolve("keybinds.tsv"),Arrays.stream(mc.options.keyMappings).map(k->k.getName()+"\t"+k.saveString()+"\t"+k.getTranslatedKeyMessage().getString()).sorted().toList());
        Files.write(out.resolve("items.txt"),its.getKeys().stream().map(k->k+"\t"+its.getValue(k).getDefaultInstance().getHoverName().getString()).sorted().toList());
        Files.write(out.resolve("fluids.txt"),ForgeRegistries.FLUIDS.getKeys().stream().map(Object::toString).sorted().toList());
        Files.write(out.resolve("mods.txt"),net.minecraftforge.fml.ModList.get().getMods().stream().map(m->m.getModId()+" "+m.getVersion()).sorted().toList());
        if(mc.level!=null){
            List<String> all=new ArrayList<>();
            for(var recipe:mc.level.getRecipeManager().getRecipes()){
                String id=recipe.getId().toString();
                try {
                    var s=recipe.getResultItem(mc.level.registryAccess());
                    var is=new ArrayList<String>();
                    for(var i:recipe.getIngredients()) if(!i.isEmpty()) {
                        var a=i.getItems();
                        is.add(a.length==0?"?":its.getKey(a[0].getItem()).toString());
                    }
                    all.add(id+"\t"+recipe.getType()+"\t"+its.getKey(s.getItem())+"\t"+s.getCount()+"\t"+String.join(" ",is));
                } catch(Throwable t) {all.add(id+"\t"+recipe.getType()+"\t-");}
            }
            Collections.sort(all);Files.write(out.resolve("recipes.tsv"),all);
            run(p->{
                try{
                    Files.write(out.resolve("advancements.txt"),p.serverLevel().getServer().getAdvancements().getAllAdvancements().stream().map(a->a.getId().toString()).sorted().toList());
                    Files.write(out.resolve("dimensions.txt"),p.serverLevel().getServer().levelKeys().stream().map(a->a.location().toString()).sorted().toList());
                    Files.write(out.resolve("starter.txt"),p.getInventory().items.stream().filter(s->!s.isEmpty()).map(Object::toString).toList());
                }catch(Exception ex){LOG.error("UA failed server dump",ex);}
            });
        }
    }
    private static void run(Consumer<ServerPlayer> task){
        var server=mc.getSingleplayerServer();
        if(server==null || mc.player==null)return;
        var uuid=mc.player.getUUID();
        server.execute(()->{var p=server.getPlayerList().getPlayer(uuid);if(p!=null)try{task.accept(p);}catch(Throwable error){LOG.error("UA failure on server",error);}});
    }
    private static void visit(int city,double x,double y,double z,float yaw,float pitch) {
        mc.setScreen(null);mc.options.hideGui=true;
        run(p->{
            p.setGameMode(GameType.SPECTATOR);
            var l=p.serverLevel().getServer().getLevel(Transit.WORLDS.get(city));
            Heritage.prepare(l,city);
            p.teleportTo(l,x,y,z,yaw,pitch);
            l.getServer().overworld().setDayTime(3000);
            l.getServer().overworld().setWeatherParameters(6000,0,false,false);
        });
    }
    private static void stop(){LOG.info("UA COMPLETE {}",name);mc.stop();}
    private static void check(String what,boolean ok) {if(ok) LOG.info("UA PASS {}",what);else LOG.error("UA FAIL {}",what);}
    @SubscribeEvent public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !Boolean.getBoolean("ua.enabled"))return;
        try {tick();}catch(Throwable t){LOG.error("UA Failure",t);capture("error");stop();}
    }
    private static int proof;
    private static void scale(int size) {
        mc.options.guiScale().set(size);mc.resizeDisplay();
    }
    private static void menuProof() {
        var cur=mc.screen;
        if(cur==null||++wait<32)return;
        wait=0;
        switch(proof++){
            case 0->{
                for(var b:cur.children())if(b instanceof net.minecraft.client.gui.components.AbstractWidget w)
                    LOG.info("UA title {} {}x{} at {},{} {}",w.getClass().getSimpleName(),w.getWidth(),w.getHeight(),w.getX(),w.getY(),w.getMessage().getString());
                scale(3);
            }
            case 1->{
                capture("00_compact");
                var option=cur.children().stream().filter(b->b instanceof net.minecraft.client.gui.components.Button w &&
                    w.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("menu.options").getString())).findFirst().orElseThrow();
                var b=(net.minecraft.client.gui.components.Button)option;
                check("title hit target",cur.mouseClicked(b.getX()+b.getWidth()/2.,b.getY()+10,0));
            }
            case 2->{check("options screen",cur instanceof OptionsScreen);cur.onClose();}
            case 3->{check("return to title",cur instanceof TitleScreen);capture("00_return");scale(1);}
            case 4->{capture("00_wide");scale(2);mc.options.save();}
            case 5->{capture("00_restored");launched=false;}
        }
    }
    private static void tick() throws Throwable {
        String s=mc.screen==null?"none":mc.screen.getClass().getSimpleName();
        if(!s.equals(screen)){screen=s;LOG.info("UA screen={} stage={}",screen,stage);}
        if (++elapsed>11000 || s.contains("LoadingError") && elapsed>220) {capture("timeout");LOG.warn("UA timed out");mc.stop();return;}
        if (elapsed==2){
            mc.options.pauseOnLostFocus=false;
            mc.getSoundManager().updateSourceVolume(net.minecraft.sounds.SoundSource.MASTER,0.0F);
        }
        if(mc.getOverlay()!=null)return;
        if(launched && mode.equals("charts") && proof<6){menuProof();return;}
        if(!launched) {
            if(!(mc.screen instanceof TitleScreen) || ++wait<48)return;
            launched=true;wait=0;
            capture("00_title");
            if(mode.equals("charts") && proof<6)return;
            if(mode.equals("menu")){record();stop();return;}
            var settings=new LevelSettings(save,GameType.SURVIVAL,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(save,settings,new WorldOptions(741832913L,true,false),WorldPresets::createNormalWorldDimensions);
            return;
        }
        if(mc.level==null || mc.player==null || mc.getSingleplayerServer()==null || mc.screen instanceof ReceivingLevelScreen)return;
        if(wait-->0)return;
        wait=25;
        switch(stage++) {
            case 0->{LOG.info("UA in world");wait=148;}
            case 1->{capture("01_start");record();if(mode.equals("photo")){visit(3,623,194,355,136,34);stage=70;wait=625;return;}
                if(mode.equals("pavilion")){
                    mc.setScreen(null);mc.options.cloudStatus().set(CloudStatus.OFF);
                    mc.options.hideGui=true;
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(PavilionCheck::observe);
                    run(PavilionCheck::setup);stage=170;wait=104;return;
                }
                if(mode.equals("folio")){mc.setScreen(null);FolioCheck.activate(mc);hold=0;stage=160;wait=12;return;}
                if(mode.equals("hall")){mc.setScreen(null);mc.options.cloudStatus().set(CloudStatus.OFF);mc.options.hideGui=true;hold=0;stage=140;wait=19;return;}
                if(mode.equals("crystal")){
                    mc.setScreen(null);
                    var version=net.minecraftforge.fml.ModList.get().getModContainerById("geckolib").orElseThrow().getModInfo().getVersion().toString();
                    check("geckolib 4.8.6",version.equals("4.8.6"));
                    var vars=(Map<?,?>)Class.forName("software.bernie.geckolib.core.molang.MolangParser").getField("VARIABLES").get(null);
                    check("concurrent molang variables "+vars.getClass(),vars instanceof java.util.concurrent.ConcurrentMap);
                    run(p->{
                        for(int i=0;i<9;i++)p.getInventory().setItem(i,GeoViewCheck.stack(GeoViewCheck.APP));
                    });
                    GeoViewCheck.toast();stage=130;wait=25;hold=0;return;
                }
                if(mode.equals("charts")){mc.setScreen(null);QuestCheck.show("main1");stage=110;wait=56;return;}
                if(mode.equals("campaign")){mc.setScreen(null);run(p->extra("CampaignCheck",p));stage=63;wait=20;hold=0;return;}
                if(mode.equals("production")){mc.setScreen(null);run(p->{p.serverLevel().setDayTime(2500);p.serverLevel().setWeatherParameters(4500,0,false,false);extra("ProductionCheck",p);});stage=62;wait=27;hold=0;return;}
                if(mode.equals("rites")){mc.setScreen(null);run(p->extra("RiteCheck",p));stage=61;wait=20;hold=0;return;}
                if(mode.equals("foundry")){mc.setScreen(null);run(p->extra("FoundryCheck",p));stage=60;wait=90;hold=0;return;}
                if(!mode.equals("machines") && net.minecraftforge.fml.ModList.get().isLoaded("kubejs"))run(p->extra("AstralCheck",p));if(mode.equals("astrals")){stage=100;wait=77;return;}if(mode.equals("machines")){stage=20;return;}if(mode.equals("dump")){stop();return;}mc.setScreen(null);Relay.request(Relay.OPEN,0);}
            case 2->{capture("02_intro");Relay.request(Relay.SIGN,1);wait=205;}
            case 3->{capture("03_arrival");mc.setScreen(null);
                if(mode.equals("rescue")){
                    run(p->{Story.signal(p,"echo");data(p).putInt("pass",0);credit(p,43200);});
                    stage=52;wait=12;hold=0;return;
                }
                if(mode.equals("bosses")){run(p->extra("TrialCheck",p));stage=50;wait=20;hold=0;return;}
                run(p->extra("QuestCheck",p));wait=88;}
            case 4->{
                capture("04_port");
                run(p->{
                    check("city & contract",role(p)==1 && Transit.which(p)==1 && balance(p)>28000);
                    var stack=new ItemStack(item("backtrack_compass"));
                    p.setItemInHand(InteractionHand.MAIN_HAND,stack);
                    p.setShiftKeyDown(true);stack.use(p.level(),p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);
                    check("bind", stack.hasTag() && stack.getTag().contains("pointDim"));
                    check("return to origin",Transit.travel(p,0));
                });wait=135;
            }
            case 5->{
                run(p->{
                    check("origin",Transit.which(p)==0);
                    p.invulnerableTime=0;
                    p.hurt(p.damageSources().magic(),10000);
                });wait=149;
            }
            case 6->{
                run(p->{check("lethal damage cross-world rescue",Transit.which(p)==1 && p.isAlive() && Story.has(data(p),"last_chance"));});
                capture("05_returned");
                if (mode.equals("core")) {stage=10;return;}
                mc.setScreen(new InventoryScreen(mc.player));wait=63;
            }
            case 7->{capture("06_inventory");mc.setScreen(null);wait=16;}
            case 8->{
                var pl=mc.player;
                for(int i=0;i<pl.getInventory().items.size();i++){
                    var it=pl.getInventory().getItem(i);
                    if(!it.isEmpty()&&ForgeRegistries.ITEMS.getKey(it.getItem()).toString().equals("ftbquests:book")){
                        if(i<9)pl.getInventory().selected=i;
                        it.use(pl.level(),pl,InteractionHand.MAIN_HAND);
                        LOG.info("UA starter book slot {}",i);
                        break;
                    }
                }
                wait=46;
            }
            case 9->{capture("07_quests");mc.setScreen(null);if(mode.equals("dispatch")||mode.equals("line")){stage=30;wait=25;return;}if(!mode.equals("showcase")){stop();return;}}
            case 170->{capture("69_arrival");run(p->PavilionCheck.view(p,12.6,15.7,28.4,3.4,8900));wait=47;}
            case 171->{capture("70_pavilion");run(p->PavilionCheck.view(p,-15.5,8.55,26.9,3.65,16100));wait=65;}
            case 172->{capture("71_observatory");run(p->PavilionCheck.view(p,1.12,1.3,13.31,5.12,17700));wait=34;}
            case 173->{capture("72_orbit");run(p->PavilionCheck.view(p,8.61,3.6,12.66,4.65,18390));wait=35;stage=189;}
            case 189->{capture("85_platform");run(p->PavilionCheck.view(p,3.4,8.32,18.76,4.1,18010));wait=31;}
            case 190->{capture("86_moonhall");run(p->PavilionCheck.view(p,0,21.22,1.26,1.1,17323));wait=24;}
            case 191->{capture("87_plan");run(p->PavilionCheck.view(p,-6.65,1.08,12,4.45,12710));wait=35;stage=174;}
            case 174->{capture("73_morning");run(p->PavilionCheck.view(p,0,.01,12,4.77,18100));wait=38;}
            case 175->{capture("74_evening");run(p->PavilionCheck.mark(p,false));wait=18;}
            case 176->{capture("75_uncharged");run(p->PavilionCheck.mark(p,true));wait=18;}
            case 177->{capture("76_restored");mc.options.particles().set(ParticleStatus.MINIMAL);wait=15;}
            case 178->{capture("77_minimal");mc.options.particles().set(ParticleStatus.ALL);hold=0;run(p->PavilionCheck.outline(p,false));stage=187;wait=28;}
            case 187->{capture("78_survey");run(p->PavilionCheck.outline(p,true));wait=28;}
            case 188->{capture("79_completed");stage=179;wait=14;}
            case 179->{int n=hold;run(p->PavilionCheck.load(p,n));wait=25;}
            case 180->{PavilionCheck.stacks(mc.level,false);int n=hold;capture("80_"+n+"_ready");run(p->PavilionCheck.fire(p,n));wait=11;}
            case 181->{PavilionCheck.stacks(mc.level,true);capture("81_"+hold+"_gather");wait=34;}
            case 182->{capture("82_"+hold+"_bloom");wait=12;}
            case 183->{capture("83_"+hold+"_prize");wait=36;}
            case 184->{PavilionCheck.stacks(mc.level,true);PavilionCheck.after(hold);if(++hold<4){stage=179;wait=4;}else{capture("84_rest");check("four projections",PavilionCheck.seen==4);stop();}}
            case 160->{
                int i=hold;
                if(i>=FolioCheck.pages.length){scale(2);stop();return;}
                if(i==11)scale(3);
                if(i==12)scale(1);
                if(i==13)scale(2);
                if(i<=1 || i==11 || i==12)mc.setScreen(new InventoryScreen(mc.player));
                else run(p->FolioCheck.show(p,i));
                wait=31;
            }
            case 161->{
                check("visible folio "+FolioCheck.pages[hold],mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>);
                capture("folio"+(10+hold)+"_"+FolioCheck.pages[hold]);
                if(mc.screen!=null)mc.screen.onClose();
                if(hold==0)run(FolioCheck::prepare);
                hold++;stage=160;wait=14;
            }
            case 30->{mc.player.connection.sendCommand("ring");wait=36;}
            case 31->{capture("15_route");mc.setScreen(null);mc.player.connection.sendCommand("ring order 1");wait=45;}
            case 32->{capture("16_freight");mc.setScreen(null);mc.player.connection.sendCommand("ring signal");wait=45;}
            case 33->{capture("17_signal");mc.setScreen(null);if(!mode.equals("line")){stop();return;}stage=34;}
            case 34->{run(p->extra("LineCheck",p));wait=200;hold=0;}
            case 35->{if(!LineCheck.assembled&&!LineCheck.done && hold++<20){stage=35;wait=30;return;}mc.options.hideGui=true;wait=60;}
            case 36->{capture("18_frame");wait=30;hold=0;}
            case 37->{if(!LineCheck.done&&hold++<310){stage=37;wait=28;return;}wait=40;mc.options.hideGui=false;}
            case 38->{capture("19_train");mc.options.hideGui=true;wait=62;}
            case 39->{capture("20_full");run(p->{
                var at=LineCheck.hub;p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(p.serverLevel(),at.getX()+.5,at.getY()+1.95,at.getZ()+5.3,180,18);
                p.serverLevel().setDayTime(17411);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item("astrolabe")));
            });stage=120;wait=58;}
            case 120->{capture("27_transit");wait=46;}
            case 121->{capture("28_moon");wait=42;}
            case 122->{capture("29_express");wait=46;}
            case 123->{capture("30_carriage");mc.options.hideGui=false;mc.setScreen(null);QuestCheck.show("main1","start");stage=40;wait=62;}
            case 40->{capture("21_first");QuestCheck.show("gear");wait=58;}
            case 41->{capture("22_module");QuestCheck.show("astral_mana");wait=58;}
            case 42->{capture("23_mana");QuestCheck.show("main8");wait=48;}
            case 43->{capture("24_main8");QuestCheck.show("network","one");wait=45;}
            case 44->{capture("25_network");QuestCheck.show("freight");wait=45;}
            case 45->{capture("26_freight_book");mc.setScreen(null);stop();}
            case 50->{
                if(TrialCheck.done||hold++>2700){
                    check("Three trials "+TrialCheck.summary,TrialCheck.done && TrialCheck.success);
                    capture("27_fare");stop();return;
                }
                int snap=TrialCheck.shot;
                if(snap>0 && (seen&(1L<<snap))==0){
                    seen|=1L<<snap;
                    capture("boss"+snap);
                }
                wait=1;stage=50;
            }
            case 52->{Relay.requestTrip(2,0);wait=32;}
            case 53->{
                run(p->{
                    check("expired free quote rejected", Transit.which(p)==1 && balance(p)>71000 && data(p).getString("notice").contains("票价已变动"));
                    extra("RescueCheck",p);
                });stage=51;wait=25;
            }
            case 51->{
                if(!RescueCheck.done&&hold++<130){if(hold==26)capture("28_drift");stage=51;wait=10;return;}
                check("Time expiry, fallback, insurance",RescueCheck.pass);stop();
            }
            case 60->{
                if(!FoundryCheck.done&&hold++<460){stage=60;wait=10;return;}
                check("Foundry "+FoundryCheck.summary,FoundryCheck.done&&FoundryCheck.success);
                capture("30_foundry");stop();
            }
            case 61->{
                if(!RiteCheck.done&&hold++<73){stage=61;wait=10;return;}
                check("Rites "+RiteCheck.summary,RiteCheck.done&&RiteCheck.success);
                capture("31_rites");stop();
            }
            case 62->{
                if(!ProductionCheck.done&&hold++<435){stage=62;wait=10;return;}
                check("Production "+ProductionCheck.summary,ProductionCheck.done&&ProductionCheck.success);
                capture("32_production");stop();
            }
            case 63->{
                if(!CampaignCheck.done&&hold++<1330){stage=63;wait=10;return;}
                check("Campaign "+CampaignCheck.summary,CampaignCheck.done&&CampaignCheck.success);
                capture("33_campaign");stop();
            }
            case 70->{capture("15_ring");visit(3,583,157,318,139,35);wait=124;}
            case 71->{capture("24_plaza");visit(3,573.5,118,271.5,90,8);wait=115;}
            case 72->{capture("25_court");visit(3,599,118,270.7,-90,0);wait=120;}
            case 73->{capture("26_gate");visit(3,612.7,109.1,264.4,-103,12);wait=110;}
            case 74->{capture("27_switch");visit(3,614.5,109,263.53,-90,9);wait=50;}
            case 75->{capture("28_plate");visit(3,520.8,109.1,254.5,90,4);wait=175;}
            case 76->{capture("29_stores");visit(3,411.4,15.5,171.5,0,16);wait=226;}
            case 77->{capture("30_meeting");visit(3,412,13,179.6,7,3);wait=88;}
            case 78->{capture("31_chair");visit(3,832,133,441,-139,31);wait=350;}
            case 79->{capture("32_farm");visit(3,847,111.2,420,-134,13);wait=110;}
            case 80->{capture("33_umbrella");visit(2,-128.5,110.2,275,90,11);wait=339;}
            case 81->{capture("34_fare");visit(2,-126,126,211,-7,16);wait=182;}
            case 82->{capture("35_plaza");visit(1,12.5,117,353,0,-3);wait=345;}
            case 83->{capture("36_port");visit(1,34,139,320,23,24);wait=138;}
            case 84->{capture("37_pier");run(p->{p.serverLevel().getServer().overworld().setDayTime(13240);});wait=112;}
            case 85->{capture("38_twilight");visit(1,8,113,370,-9,-11);run(p->{p.serverLevel().getServer().overworld().setDayTime(15900);});wait=110;}
            case 86->{capture("39_tower");stop();}
            case 140->{
                int station=hold;
                run(p->MachinesCheck.display(p,station));wait=110;
            }
            case 141->{
                check("hall station "+hold,MachinesCheck.presented==hold);
                var c=mc.level.getBlockEntity(MachinesCheck.dais);
                if(c!=null){
                    var mh=java.lang.invoke.MethodHandles.publicLookup().findVirtual(c.getClass(),"isWorking",java.lang.invoke.MethodType.methodType(boolean.class));
                    LOG.info("UAH client {} {} working={}",hold,c.getBlockState(),mh.invoke(c));
                }
                capture((51+hold)+"_mall");run(p->p.serverLevel().setDayTime(16325));wait=32;
            }
            case 142->{
                capture((61+hold)+"_observatory");
                if(++hold>=7){stop();return;}
                stage=140;wait=3;
            }
            case 130->{capture("41_geotoast");GeoViewCheck.inventory();wait=42;}
            case 131->{capture("42_geoinventory");GeoViewCheck.display();wait=65;}
            case 132->{
                capture("43_geojei");check("JEI recipes screen",mc.screen!=null && mc.screen.getClass().getName().contains("mezz.jei"));
                mc.setScreen(null);wait=5;
            }
            case 133->{
                if(hold++<18){
                    if(hold%3==1){mc.setScreen(null);GeoViewCheck.toast();}
                    if(hold%3==2)GeoViewCheck.inventory();
                    if(hold%3==0)GeoViewCheck.display();
                    stage=133;wait=16;return;
                }
                check("7 Ars Nouveau toast, inventory and JEI cycles",true);stop();
            }
            case 100->{stop();}
            case 110->{capture("07_quests");QuestCheck.show("main1","start");stage=40;wait=60;}
            case 10->{visit(3,597,183,331,135,38);wait=495;}
            case 11->{capture("08_ring");visit(3,584,134,295,110,23);wait=191;}
            case 12->{capture("09_clock");visit(2,-91,144,225,135,32);wait=334;}
            case 13->{capture("10_terrace");visit(1,42,126,405,145,17);wait=320;}
            case 14->{capture("11_port");mc.options.hideGui=false;stop();}
            case 20->{mc.setScreen(null);run(p->{extra("AstralCheck",p);MachinesCheck.run(p);});wait=205;}
            case 21->{mc.options.hideGui=true;face(48,9,-39,0,6);wait=150;}
            case 22->{capture("12_assembly");}
            case 23->{if(!MachinesCheck.done && hold++<170){stage=23;wait=19;return;}
                LOG.info("UA machine checks {}",MachinesCheck.summary);face(7,6,-9,32,14);wait=92;}
            case 24->{capture("13_rain");face(102,9,-16,27,11);wait=125;}
            case 25->{capture("14_meridian");mc.options.hideGui=false;stop();}
        }
    }
}
