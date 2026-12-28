package cn.mukai.utprobe;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Stream;

/** Optional integrated-client audit. Never include utpackaudit in a player distribution. */
public final class QuestCheck {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ROOT = "dev.ftb.mods.ftbquests.";
    private static final Class<?>[] ZERO = {};
    private QuestCheck() {}

    private static boolean disposable(MinecraftServer s) {
        if (!Boolean.getBoolean("ua.enabled") || s == null || !s.isSingleplayer()) return false;
        String name = s.getWorldData().getLevelName();
        return name.startsWith("Audit-") && s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
                .getFileName().toString().startsWith("Audit-");
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new IllegalStateException("UAQ " + message);
    }

    // Mirrors schema.mjs. No quest IDs or translated display names are hard-coded.
    private static long id(String kind,String key) {
        try {
            byte[] bytes = ("utline-v1/" + kind + "/" + key).getBytes(StandardCharsets.UTF_8);
            return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(bytes)).getLong() & Long.MAX_VALUE;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static Class<?> fq(String name) {
        try { return Class.forName(ROOT+name); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("UAQ absent: "+name,e); }
    }
    private static Object file(String path) {
        try { return Objects.requireNonNull(fq(path).getField("INSTANCE").get(null),"FTB file unavailable"); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("UAQ unavailable: "+path,e); }
    }
    private static Object invoke(Object receiver,String fn,Class<?>[] types,Object... args) {
        Class<?> c = receiver instanceof Class<?> k ? k : receiver.getClass();
        try { return c.getMethod(fn,types).invoke(receiver instanceof Class<?> ? null : receiver,args); }
        catch (InvocationTargetException e) { throw new IllegalStateException("UAQ "+c.getName()+"."+fn,e.getCause()); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("UAQ "+c.getName()+"."+fn,e); }
    }
    private static Object get(Object object,String method) { return invoke(object,method,ZERO); }
    private static Collection<?> many(Object object,String method) { return (Collection<?>)get(object,method); }
    private static long objectId(Object o) { return (Long)get(o,"getId"); }
    private static CompoundTag exported(Object o) {
        var nbt=new CompoundTag();
        invoke(o,"writeData",new Class<?>[]{CompoundTag.class},nbt);
        return nbt;
    }
    private static void stack(ItemStack stack,String where) {
        check(!stack.isEmpty() && !stack.getItem().getClass().getSimpleName().equals("MissingItem")
                && ForgeRegistries.ITEMS.getKey(stack.getItem())!=null,"Empty/missing item at "+where);
    }
    private static void register(Set<Long> set,Object o) {
        long value=objectId(o);
        check(value>0 && set.add(value),"Invalid/duplicate FTB ID "+Long.toHexString(value));
    }
    private static Object index(Object file,String method,long id) {
        return Objects.requireNonNull(invoke(file,method,new Class<?>[]{long.class},id),method+" "+Long.toHexString(id));
    }

    /** Call after signing, while the audit player is in world one. Never force-grants a task or advancement. */
    public static void run(ServerPlayer p) {
        if (!Boolean.getBoolean("ua.enabled") || p==null) return;
        var server=p.serverLevel().getServer();
        if (!disposable(server) || !server.isSameThread() || server.getPlayerList().getPlayerCount()!=1
                || server.getPlayerList().getPlayer(p.getUUID())!=p) {
            LOG.warn("UAQ skipped outside a disposable local Audit-* world on the server thread");
            return;
        }
        try {
            var file=file("quest.ServerQuestFile");
            inspect(server,file);
            var team=invoke(fq("quest.TeamData"),"get",new Class<?>[]{Player.class},p);
            check(team!=null && get(team,"getFile")==file,"Wrong server team");
            Runnable play=()->{
                var sign=submit(server,file,team,p,"main1.start","underneathtime:story/sign");
                submit(server,file,team,p,"main1.city1","underneathtime:story/city1");
                var book=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse("ftbquests:book"));
                int before=book==null?0:p.getInventory().countItem(book);
                if(before>0) {
                    submit(server,file,team,p,"main1.book",null);
                    check(before==p.getInventory().countItem(book),"Book was consumed");
                } else LOG.warn("UAQ starter FTB book missing from inventory");
                claimSample(team,p,sign);
            };
            invoke(file,"withPlayerContext",new Class<?>[]{ServerPlayer.class,Runnable.class},p,play);
            LOG.info("UAQ PASS file, advancement validation, real submissions and limited reward claims");
        } catch (RuntimeException e) {
            LOG.error("UAQ FAIL",e);
            throw e;
        } catch (Exception e) {
            LOG.error("UAQ FAIL",e);
            throw new IllegalStateException(e);
        }
    }

    private static void inspect(MinecraftServer server,Object file) throws Exception {
        Set<String> names=new TreeSet<>();
        Set<Long> ids=new HashSet<>(), targets=new HashSet<>(), questIds=new HashSet<>();
        Map<String,Integer> taskKinds=new TreeMap<>(), rewardKinds=new TreeMap<>(), sizes=new TreeMap<>();
        Set<String> missing=new TreeSet<>();
        int tasks=0, rewards=0, links=0, advance=0;
        var chapters=many(file,"getAllChapters");
        for(var chapter:chapters) {
            register(ids,chapter);
            String name=(String)get(chapter,"getFilename");
            check(names.add(name) && objectId(chapter)==id("chapter",name),"Chapter ID mismatch "+name);
            var quests=many(chapter,"getQuests");
            sizes.put(name,quests.size());
            check(!quests.isEmpty(),"Empty chapter "+name);
            for(var link:many(chapter,"getQuestLinks")) {
                register(ids,link);
                check(((Optional<?>)get(link,"getQuest")).isPresent(),"Broken chapter link in "+name);
                links++;
            }
            for(var q:quests) {
                register(ids,q);
                questIds.add(objectId(q));
                String where=name+"/"+get(q,"getRawTitle");
                var dependencies=(Stream<?>)get(q,"streamDependencies");
                dependencies.forEach(other->targets.add(objectId(other)));
                var conditions=many(q,"getTasks");
                check(!conditions.isEmpty(),"No tasks in "+where);
                for(var t:conditions) {
                    register(ids,t);
                    tasks++;
                    String kind=t.getClass().getSimpleName();
                    taskKinds.merge(kind,1,Integer::sum);
                    switch(kind) {
                        case "AdvancementTask" -> {
                            String raw=exported(t).getString("advancement");
                            var key=ResourceLocation.tryParse(raw);
                            if(key==null || server.getAdvancements().getAdvancement(key)==null) missing.add(raw+" at "+where);
                            advance++;
                        }
                        case "ItemTask" -> {
                            stack((ItemStack)get(t,"getItemStack"),where);
                            check(!(Boolean)get(t,"consumesResources"),"Consuming item task "+where);
                        }
                        case "LocationTask","DimensionTask" -> {
                            String dimension=exported(t).getString("dimension");
                            check(server.levelKeys().stream().anyMatch(k->k.location().toString().equals(dimension)),
                                    "Unknown dimension "+dimension+" at "+where);
                        }
                        case "KillTask","CheckmarkTask" -> {}
                        default -> throw new IllegalStateException("UAQ Unexpected task "+kind+" at "+where);
                    }
                }
                for(var r:many(q,"getRewards")) {
                    register(ids,r);
                    rewards++;
                    String kind=r.getClass().getSimpleName();
                    rewardKinds.merge(kind,1,Integer::sum);
                    if(kind.equals("ItemReward")) {
                        stack((ItemStack)get(r,"getItem"),where);
                        check((Integer)get(r,"getCount")>0,"Empty reward "+where);
                    } else if(kind.equals("XPReward")) check(exported(r).getInt("xp")>0,"Empty XP "+where);
                    else throw new IllegalStateException("UAQ Unexpected reward "+kind+" at "+where);
                }
            }
        }
        LOG.info("UAQ loaded chapters={} quests={} tasks={} advancements={} rewards={} links={} ids={} counts={}",
                names.size(),questIds.size(),tasks,advance,rewards,links,ids.size(),sizes);
        LOG.info("UAQ types={} rewardTypes={} unresolved={}",taskKinds,rewardKinds,missing);
        check(missing.isEmpty(),"Missing advancements "+missing);
        targets.removeAll(questIds);
        check(targets.isEmpty(),"Dependency target missing "+targets);
        check(names.containsAll(List.of("main1","main2","main3","main4","main5","main6","main7","legacy","gear")),
                "Missing campaign chapters");
        check(questIds.size()>=193 && advance>=166 && rewards>=219,"Incomplete quest file");
        var dir=FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests/chapters");
        if(Files.isDirectory(dir)) {
            Set<String> installed=new TreeSet<>();
            try(var list=Files.list(dir)) {
                list.map(f->f.getFileName().toString()).filter(f->f.endsWith(".snbt"))
                        .forEach(s->installed.add(s.substring(0,s.length()-5)));
            }
            check(installed.equals(names),"Chapter files "+installed+" differ from loaded "+names);
        }
    }

    private static boolean done(Object team,Object obj) {
        return (Boolean)invoke(team,"isCompleted",new Class<?>[]{fq("quest.QuestObject")},obj);
    }
    private static Object submit(MinecraftServer server,Object file,Object team,ServerPlayer p,String key,String expected) {
        var q=index(file,"getQuest",id("quest",key));
        boolean before=done(team,q);
        var tasks=many(q,"getTasks");
        check(tasks.size()==1,"Expected a single condition in "+key);
        var task=tasks.iterator().next();
        if(expected!=null) {
            check(expected.equals(exported(task).getString("advancement")),"Wrong advancement for "+key);
            var a=server.getAdvancements().getAdvancement(ResourceLocation.tryParse(expected));
            check(a!=null && p.getAdvancements().getOrStartProgress(a).isDone(),"Sign and arrive first: "+expected);
            check((Boolean)invoke(task,"canSubmit",new Class<?>[]{fq("quest.TeamData"),ServerPlayer.class},team,p),
                    "FTB cannot see "+expected);
        } else {
            check(task.getClass().getSimpleName().equals("ItemTask") && !(Boolean)get(task,"consumesResources"),
                    "Expected non-consuming book check");
        }
        if(!before) check((Boolean)invoke(team,"canStartTasks",new Class<?>[]{fq("quest.Quest")},q),
                "Prerequisites not met for "+key);
        invoke(task,"submitTask",new Class<?>[]{fq("quest.TeamData"),ServerPlayer.class},team,p);
        boolean after=done(team,q);
        LOG.info("UAQ submit {} before={} after={} advancement={}",key,before,after,expected);
        check(after && done(team,task),"Actual submission failed "+key);
        return q;
    }

    private static void claimSample(Object team,ServerPlayer p,Object q) {
        check(done(team,q),"Reward requested before completion");
        var type=fq("quest.reward.Reward");
        int checked=0;
        for(var reward:many(q,"getRewards")) {
            boolean torch=reward.getClass().getSimpleName().equals("ItemReward") &&
                    ((ItemStack)get(reward,"getItem")).is(Items.TORCH);
            boolean xp=reward.getClass().getSimpleName().equals("XPReward");
            if(!torch && !xp) continue;
            check(++checked<=2,"Refusing unrelated rewards");
            int units=torch?(Integer)get(reward,"getCount"):exported(reward).getInt("xp");
            check(units>0 && units<=32,"Unsafe reward quantity "+units);
            var read=new Class<?>[]{UUID.class,type};
            var write=new Class<?>[]{ServerPlayer.class,type,boolean.class};
            if((Boolean)invoke(team,"isRewardClaimed",read,p.getUUID(),reward)) {
                LOG.info("UAQ {} already claimed; did not grant it again",torch?"torch":"xp");
                continue;
            }
            int before=torch?p.getInventory().countItem(Items.TORCH):p.totalExperience;
            invoke(team,"claimReward",write,p,reward,false);
            int after=torch?p.getInventory().countItem(Items.TORCH):p.totalExperience;
            check((Boolean)invoke(team,"isRewardClaimed",read,p.getUUID(),reward),"Claim flag not set");
            check(after-before==units,"Wrong payout "+(torch?"torch":"xp")+" expected="+units+" got="+(after-before));
            // Replaying the same public claim path must be a no-op.
            invoke(team,"claimReward",write,p,reward,false);
            int repeat=torch?p.getInventory().countItem(Items.TORCH):p.totalExperience;
            check(repeat==after,"Duplicate payout");
            LOG.info("UAQ claim {} expected={} delta={} duplicateDelta={}",torch?"torch":"xp",units,after-before,repeat-after);
        }
        check(checked==2,"Expected XP and torches in main1.start");
    }

    /** Render thread only, after client sync. Example: show("gear") or show("main1","start"). */
    public static boolean show(String chapter) { return show(chapter,null); }
    public static boolean show(String chapter,String key) {
        if(!Boolean.getBoolean("ua.enabled")) return false;
        Minecraft mc=Minecraft.getInstance();
        if(!mc.isSameThread() || mc.player==null || !disposable(mc.getSingleplayerServer())) return false;
        try {
            var client=file("client.ClientQuestFile");
            Object group=index(client,"getChapter",id("chapter",chapter));
            boolean detail=key!=null && !key.isBlank();
            Object target=detail?index(client,"getQuest",id("quest",chapter+"."+key)):group;
            if(detail) check(get(target,"getChapter")==group,"Wrong chapter "+chapter);
            invoke(fq("client.ClientQuestFile"),"openBookToQuestObject",new Class<?>[]{long.class},objectId(target));
            LOG.info("UAQ show {} {} target={}",chapter,detail?key:"overview",get(target,"getRawTitle"));
            return true;
        } catch (RuntimeException error) {
            LOG.error("UAQ display failed "+chapter+"."+key,error);
            return false;
        }
    }
}
