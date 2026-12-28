// Console harness built separately. No test entry point is compiled into any player program.
using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Markup;
internal static class Tests {
    static void Capture(FrameworkElement item,string path,int width,int height) {
        item.Measure(new Size(width,height));item.Arrange(new Rect(0,0,width,height));item.UpdateLayout();
        var render=new RenderTargetBitmap(width,height,96,96,PixelFormats.Pbgra32);render.Render(item);
        var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(render));
        using(var stream=File.Create(path))png.Save(stream);
    }
    static void Render(string root,string to) {
        var app=new Application();
        var win=new Desk(root);
        var item=win.Find<Grid>("Layout");
        Capture(item,to+"-ready.png",782,514);
        win.Paint(new Report(56,"正在本机安装 Forge 47.4.10","已用 42 秒    ·    首次运行需要一些时间"));
        Capture(item,to+"-busy.png",782,514);
        string custom=File.ReadAllText(Path.Combine(root,@"Play\PCL\Custom.xaml"));
        string url=System.Security.SecurityElement.Escape(Path.Combine(root,"Play")+@"\");
        var spec="<StackPanel xmlns=\"http://schemas.microsoft.com/winfx/2006/xaml/presentation\">"+custom.Replace("{path}",url)+"</StackPanel>";
        var view=(FrameworkElement)XamlReader.Parse(spec);
        Capture(view,to+"-pcl.png",450,360);
        app.Shutdown();
    }
    [STAThread] public static int Main(string[] args){
        Console.OutputEncoding=Encoding.UTF8;
        int update=-10;
        var stop=new CancellationTokenSource();
        DateTime t=DateTime.UtcNow;
        try{
            if(args[0]=="ui"){Render(args[1],args[2]);return 0;}
            var test=new Helper(args[1],r=>{
                if(r.Value-update>=10||r.Value==100){
                    Console.WriteLine("{0}  {1}  {2} ",r.Value,r.Title,r.Detail);update=r.Value;
                }
            },Console.WriteLine,stop.Token);
            test.AllowInternet=args.Contains("--network");
            foreach(string e in args.Skip(2)) if(!e.StartsWith("--")) test.Source(e);
            if(args[0]=="ready"){
                bool ready=test.QuickReady();Console.WriteLine("Quick readiness "+ready);return ready?0:1;
            }
            if(args[0]=="cancel")stop.CancelAfter(150);
            if(args[0]=="autocache") test.Defaults();
            try{test.Run();}
            catch(Broken b){
                if(args[0]!="restore")throw;
                Console.WriteLine("Repairing "+b.Damage.Count+" entries");test.Restore(args[2],b.Damage);test.Run();
            }
            if(!test.QuickReady())throw new Exception("Quick check failed.");
            if(test.Waiting!=0)throw new Exception("Assets still pending: "+test.Waiting);
            Console.WriteLine("PASS  Reused="+test.Reused+"   Fetched="+test.Fetched+"  Repaired="+test.Repaired+"  t="+(int)(DateTime.UtcNow-t).TotalSeconds);
            return 0;
        }catch(OperationCanceledException){if(args[0]=="cancel"){Console.WriteLine("PASS: cancellation");return 0;}return 5;}
        catch(Exception e){
            if(e is Broken)Console.WriteLine("First faults: "+String.Join(" / ",((Broken)e).Damage.Take(6).Select(x=>x.Key)));
            Console.WriteLine(e);return 2;
        }
    }
}
