import dev.ftb.mods.ftblibrary.snbt.SNBT;
import com.google.gson.JsonParser;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/**
 * Source-mode, offline validation. Reads with the actual unmodified FTB Library parser.
 * The m_* names below belong to Minecraft 1.20.1's SRG namespace, also used by release jars.
 * No mod loader, game client, world, or user configuration is started or touched.
 */
public final class FTBReadAudit {
    static final Set<String> ids = new HashSet<>(), nodes = new HashSet<>(), targets = new HashSet<>();
    static final Set<String> groups = new HashSet<>();
    static final Map<String,Integer> kinds = new TreeMap<>();
    static int files, rewards;
    static String source = "sample";

    static void check(boolean yes,String message) {
        if (!yes) throw new IllegalStateException(source + " - " + message);
    }
    static String name(CompoundTag tag,String key) {
        String s=tag.m_128461_(key);
        check(!s.isBlank(), "Missing string " + key);
        return s;
    }
    static String register(CompoundTag tag) {
        String id = name(tag,"id");
        check(id.matches("[0-7][0-9A-F]{15}") && Long.parseLong(id,16)>0 && ids.add(id), "Repeated/invalid ID " + id);
        return id;
    }
    static void icon(CompoundTag tag,String key) {
        String id=name(tag,key);
        check(id.matches("[a-z0-9_.-]+:[a-z0-9/_.-]+"),"Invalid resource " + id);
        if(id.startsWith("minecraft:") || id.startsWith("ftbquests:")) {
            String[] parts=id.split(":");
            String path="assets/"+parts[0]+"/models/item/"+parts[1]+".json";
            check(FTBReadAudit.class.getClassLoader().getResource(path)!=null, "Unresolved item model " + id);
        }
    }
    static CompoundTag read(Path path) throws Exception {
        source=path.getFileName().toString();
        files++;
        var data=SNBT.readLines(Files.readAllLines(path));
        check(data!=null,"Parser returned null");
        // Both directions use FTB's own syntax, including typed arrays and signed coordinates.
        var copy=SNBT.readLines(SNBT.writeLines(data));
        check(data.equals(copy),"Reading after write changed data");
        return data;
    }
    static void task(CompoundTag t) {
        register(t);
        String type=name(t,"type");
        kinds.merge(type,1,Integer::sum);
        switch(type) {
            case "item" -> {
                icon(t,"item");
                check(t.m_128454_("count")>0 && !t.m_128471_("consume_items") && !t.m_128471_("match_nbt"),"Unsafe item check");
            }
            case "advancement" -> {
                String id=name(t,"advancement");
                if (id.startsWith("minecraft:")) {
                    String path="data/minecraft/advancements/"+id.substring(10)+".json";
                    check(FTBReadAudit.class.getClassLoader().getResource(path)!=null, "Unknown vanilla advancement " + id);
                }
            }
            case "kill" -> { name(t,"entity"); check(t.m_128454_("value")>0,"No kills"); }
            case "location" -> {
                name(t,"dimension");
                check(!t.m_128471_("ignore_dimension") && t.m_128465_("position").length==3
                        && t.m_128465_("size").length==3 && Arrays.stream(t.m_128465_("size")).allMatch(n->n>0),
                        "Invalid detection box");
            }
            case "dimension" -> name(t,"dimension");
            case "checkmark" -> name(t,"title");
            default -> throw new IllegalArgumentException("Unknown task " + type);
        }
    }
    static void reward(CompoundTag r) {
        register(r);
        switch(name(r,"type")) {
            case "item" -> { icon(r,"item"); check(r.m_128451_("count")>0,"Bad reward count"); }
            case "xp" -> check(r.m_128451_("xp")>0,"Bad XP");
            default -> throw new IllegalArgumentException("Unknown reward");
        }
        rewards++;
    }
    static void point(CompoundTag q) {
        check(q.m_128425_("x",6) && q.m_128425_("y",6), "Coordinates must be double tags");
    }
    static void quest(CompoundTag q) {
        String id = register(q);
        nodes.add(id);
        name(q,"title"); icon(q,"icon"); point(q);
        check(!q.m_128437_("description",8).isEmpty(), "No instructions for " + id);
        ListTag tasks=q.m_128437_("tasks",10);
        check(!tasks.isEmpty(),"No tasks for " + id);
        for (var t:tasks) task((CompoundTag)t);
        for (var r:q.m_128437_("rewards",10)) reward((CompoundTag)r);
        ListTag deps=q.m_128437_("dependencies",8);
        for(int i=0;i<deps.size();i++) targets.add(deps.m_128778_(i));
    }
    static void chapter(Path file) throws Exception {
        var c=read(file);
        register(c);
        name(c,"title"); icon(c,"icon");
        check((name(c,"filename")+".snbt").equals(source),"Filename mismatch");
        check(groups.contains(name(c,"group")),"Unlinked group");
        var quests=c.m_128437_("quests",10);
        check(!quests.isEmpty(),"Empty chapter");
        for(var q:quests) quest((CompoundTag)q);
        for(var e:c.m_128437_("quest_links",10)) {
            var link=(CompoundTag)e;
            register(link); point(link);
            targets.add(name(link,"linked_quest"));
        }
    }
    static void mounted(Path folder) throws Exception {
        int files=0, packed=0;
        try(Stream<Path> paths=Files.list(folder)) {
            for(Path f:paths.sorted().filter(p->p.toString().endsWith(".json")).toList()) {
                source=f.getFileName().toString();
                var tree=JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                var criteria=tree.getAsJsonObject("criteria");
                check(criteria.size()>0,"Empty criterion");
                for(String condition:criteria.keySet()) {
                    var c=criteria.getAsJsonObject(condition);
                    check(c.get("trigger").getAsString().equals("minecraft:inventory_changed"),"Wrong trigger");
                    var slot=c.getAsJsonObject("conditions").getAsJsonArray("items").get(0).getAsJsonObject();
                    check(slot.getAsJsonArray("items").size()>0,"Missing item");
                    if (!slot.has("nbt")) continue;
                    var nbt=slot.get("nbt");
                    // Minecraft's actual advancement matcher must accept module names and real ItemStack metadata.
                    var predicate=NbtPredicate.m_57481_(nbt);
                    var original=TagParser.m_129359_(nbt.getAsString());
                    var modules=original.m_128469_("UTAbyssDial").m_128437_("Inlays",10);
                    var stacks=new ArrayList<String>();
                    for(var entry:modules) {
                        String id=name((CompoundTag)entry,"id");
                        stacks.add("{id:\""+id+"\",Count:1b,tag:{display:{Name:'custom'}}}");
                    }
                    Collections.reverse(stacks);
                    String start="{Damage:55,UTAbyssDial:{Seconds:900,Depth:2b,Pulse:1b,Inlays:[",end="]}}";
                    check(predicate.m_57483_(TagParser.m_129359_(start+String.join(",",stacks)+end)),
                            "False negative with reordered named inlays");
                    String negative="{Damage:0,UTAbyssDial:{Seconds:900,Depth:1b,Pulse:0b,Inlays:[";
                    if(!stacks.isEmpty()) stacks.remove(0);
                    check(!predicate.m_57483_(TagParser.m_129359_(negative+String.join(",",stacks)+end)),
                            "Matched incomplete assembly");
                    packed++;
                }
                files++;
            }
        }
        check(packed>0,"No actual gear NBT checks");
        System.out.println("Inventory criteria PASS. Files "+files+", NBT predicates "+packed+
                ", positive and negative cases each");
    }
    public static void main(String[] args) throws Exception {
        var micro=SNBT.readLines(List.of("{","a:[I; -8, 2, 13]","b:123L","x:0.0d","y:-2.5d","ok:true","}"));
        check(micro.m_128465_("a")[0]==-8 && micro.m_128454_("b")==123 && micro.m_128471_("ok"),"Parser probe");
        point(micro);
        if(args.length==0) {
            System.out.println("FTB SNBT parser ready");
            return;
        }
        Path root=Path.of(args[0]);
        var data=read(root.resolve("data.snbt"));
        check(data.m_128451_("version")==13 && !data.m_128471_("default_consume_items"),"Bad version or consumable items");
        icon(data,"icon");
        check(name(data,"title").contains("明日环线"), "Chinese text did not survive");
        var book=read(root.resolve("chapter_groups.snbt"));
        for(var obj:book.m_128437_("chapter_groups",10)) {
            var g=(CompoundTag)obj;
            name(g,"title");
            groups.add(register(g));
        }
        try(Stream<Path> paths=Files.list(root.resolve("chapters"))) {
            for(Path p:paths.sorted().filter(f->f.toString().endsWith(".snbt")).toList()) chapter(p);
        }
        targets.removeAll(nodes);
        check(targets.isEmpty(),"Dangling references " + targets);
        check(!nodes.isEmpty(),"No quests found");
        if(args.length>1) mounted(Path.of(args[1]));
        System.out.println("FTB Library read/write PASS. Files " + files + ", groups " + groups.size() +
                ", quests " + nodes.size()+", unique IDs "+ids.size()+", rewards "+rewards+", tasks "+kinds);
    }
}
