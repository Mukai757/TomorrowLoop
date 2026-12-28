import dev.latvian.mods.rhino.Context;
import java.nio.file.Files;
import java.nio.file.Path;

/** Headless regression check using the exact bundled Rhino engine. Does not start Minecraft. */
public final class RhinoSurvey {
    public static void main(String[] args) throws Exception {
        var cx=Context.enter();
        var scope=cx.initStandardObjects();
        String prelude="""
            var k='kubejs:astral_';
            var rice=k+'moonrice',flower=k+'dawnflower';
            var handlers={},messages=[];
            var Text={of:s=>s};
            var BlockEvents={rightClicked:(k,f)=>{handlers[k]=f;}};
            var ServerEvents={recipes:f=>{}};
            function block(x,z) {
              var a=x===0&&z===0,b=x===1&&z===0,c=x===-2&&z===2;
              var id=(a||c)?rice:b?flower:'minecraft:air';
              return {
                getId:()=>id,
                getLight:()=>15,
                getProperties:()=>({age:c?'1':'7'}),
                getDown:()=>({getId:()=>b||c?'farmersdelight:rich_soil_farmland':'minecraft:farmland'}),
                getNorth:()=>block(x,z-1),getSouth:()=>block(x,z+1),
                getEast:()=>block(x+1,z),getWest:()=>block(x-1,z),
                offset:(dx,dy,dz)=>block(x+dx,z+dz)
              };
            }
            function inspect(x,z,id) {
              var b=block(x,z);
              handlers[b.getId()]({item:{id:k+id},block:b,player:{setStatusMessage:s=>messages.push(s)}});
            }
            """;
        String test="""
            inspect(0,0,'ephemeris');
            inspect(-2,2,'ephemeris');
            inspect(1,0,'verdant_core');
            inspect(0,0,'orbit_weave');
            messages.join('\\n').replace(/§./g,'');
            """;
        String file=args.length>0?args[0]:"overrides/kubejs/server_scripts/ut_astral.js";
        cx.evaluateString(scope,prelude,"field.js",1,null);
        cx.evaluateString(scope,Files.readString(Path.of(file)),file,1,null);
        String result=cx.evaluateString(scope,test,"scan.js",1,null).toString();
        System.out.println(result);
        for(String expected:new String[]{"月晷稻 成熟","1/7","成熟 2/2","成熟 2/3","沃土 2","间作 2","缺光 0"}) {
            if(!result.contains(expected))throw new AssertionError("Missing "+expected);
        }
        System.out.println("Rhino field reports passed.");
    }
}
