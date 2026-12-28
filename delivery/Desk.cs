using System;
using System.Collections.Generic;
using System.Text;
using System.Diagnostics;
using System.Reflection;
using System.IO;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Markup;
using System.Windows.Threading;
using System.Runtime.InteropServices;
[assembly:AssemblyTitle("时空深渊 · 首次准备")]
[assembly:AssemblyDescription("核对随包的本地文件并准备 Forge 1.20.1，客户端使用原版 PCL")]
[assembly:AssemblyProduct("时空深渊 · 星图美术版")]
[assembly:AssemblyVersion("1.0.1.0")]
[assembly:AssemblyFileVersion("1.0.1.0")]
internal sealed class Desk {
    private readonly string root;
    private readonly bool server=Helper.Server;
    public readonly Window Window;
    private readonly Button primary, source, repair, help;
    private readonly TextBlock state, detail, percent, hint;
    private readonly Border track, fill;
    private readonly object logLock=new object();
    private readonly DispatcherTimer progress;
    private CancellationTokenSource active;
    private string chosen="";
    private volatile Report report;
    private List<Row> broken;
    private bool closing;
    private readonly string caption;
    public T Find<T>(string key) where T:FrameworkElement { return (T)Window.FindName(key); }
    public Desk(string folder) {
        root=folder;
        using(var res=Helper.Resource("window")) Window=(Window)XamlReader.Load(res);
        primary=Find<Button>("Start");source=Find<Button>("Source");repair=Find<Button>("Repair");help=Find<Button>("Help");
        state=Find<TextBlock>("State");detail=Find<TextBlock>("Detail");percent=Find<TextBlock>("Percent");hint=Find<TextBlock>("Hint");
        fill=Find<Border>("Fill");track=Find<Border>("Track");
        var shot=new BitmapImage();
        using(var stream=Helper.Resource("cover")){
            shot.BeginInit();shot.CacheOption=BitmapCacheOption.OnLoad;shot.StreamSource=stream;shot.EndInit();shot.Freeze();
        }
        Find<Image>("Hero").Source=shot;
        Window.Title="时空深渊  ·  "+Helper.Edition;
        var bounds=SystemParameters.WorkArea;
        double ratio=Math.Min(1,Math.Min((bounds.Width-12)/Window.Width,(bounds.Height-12)/Window.Height));
        Window.Width*=ratio;Window.Height*=ratio;
        Find<TextBlock>("TitleName").Text=Product.Name;
        Find<TextBlock>("Kind").Text=server?"本机服务端":Product.Mode==0?"独立模组":"整合包";
        Find<TextBlock>("Caption").Text=Product.Mode==0?"你寻求力量，而我会赠予你知识。":server?"在自己的电脑上开一座试验车站。":"穿过三座旧城，开出第一班驶向明天的列车。";
        progress=new DispatcherTimer{Interval=TimeSpan.FromMilliseconds(95)};
        progress.Tick+=(s,e)=>{if(report!=null) Paint(report);};
        if(server){
            Find<TextBlock>("StepA").Text="准备本机文件";
            Find<TextBlock>("StepB").Text="自行阅读并决定许可";
            Find<TextBlock>("StepC").Text="通过客户端加入";
            state.Text="只在本机运行   ·   127.0.0.1";
            detail.Text="自动复用整合包的 115 个模组，缺少的原版文件从官方获取。首次打开服务端将生成 eula.txt 后退出，阅读并自行决定是否接受，再次双击本入口即可。";
            hint.Text="玩单人无需此步骤。运行后在服务端控制台输入 stop 安全关闭。";
            caption="准备并启动本机服务端";
        } else {
            state.Text=Product.Mode==1?"132 个模组、任务与配方已放好":"独立模组和星图界面包已放好";
            detail.Text="优先复用本地已有的 Minecraft 1.20.1 文件，缺少的部分由官方提供。\n首次最多需要下载约 655 MiB。请在 PCL 中登录拥有 Java 版的微软账号。";
            hint.Text="用过其他启动器？可选它的 .minecraft 目录，节省首次联网时间。";
            caption="准备并打开 PCL";
        }
        primary.Content=caption;
        primary.Click+=(s,e)=>{if(active!=null)Cancel();else Begin(null);};
        source.Click+=(s,e)=>SelectFolder();
        help.Click+=(s,e)=>OpenGuide();
        repair.Click+=(s,e)=>SelectArchive();
        Window.Closing+=(s,e)=>{if(active!=null){e.Cancel=true;closing=true;Cancel();}};
    }
    private void Write(string t) {
        try{
            string dir=Path.Combine(root,server?Product.ServerDir:@"Play\Forge");
            if(!Directory.Exists(dir))return;
            lock(logLock)File.AppendAllText(Path.Combine(dir,"准备记录.txt"),DateTime.Now.ToString("MM-dd HH:mm:ss")+"  "+t+Environment.NewLine,Encoding.UTF8);
        }catch(IOException){}catch(UnauthorizedAccessException){}
    }
    public void Paint(Report p){
        track.Visibility=Visibility.Visible;
        hint.Visibility=Visibility.Collapsed;
        state.Text=p.Title;detail.Text=p.Detail;
        percent.Text=p.Value+"%";
        fill.Width=714.0*p.Value/100.0;
    }
    private void SelectFolder(){
        using(var dlg=new System.Windows.Forms.FolderBrowserDialog()){
            dlg.Description=server?"选择已有的 1.20.1 Forge 服务端目录，可复用官方文件。":"选择已有的 .minecraft 文件夹、其外层游戏目录或 1.20.1 实例目录。只会复用核验通过的游戏文件。";
            dlg.ShowNewFolderButton=false;
            if(dlg.ShowDialog()!=System.Windows.Forms.DialogResult.OK)return;
            chosen=dlg.SelectedPath;
            hint.Text="优先复用    "+chosen;hint.ToolTip=chosen;
        }
    }
    private void OpenGuide(){
        try{
            string path=Path.Combine(root,server?Product.ServerDir:"","使用说明.html");
            if(!File.Exists(path))throw new FileNotFoundException();
            Process.Start(new ProcessStartInfo(path){UseShellExecute=true});
        }catch(Exception){MessageBox.Show(Window,"请检查是否完整解压了文件夹。说明书与启动入口在同一层。","使用说明");}
    }
    private void SelectArchive(){
        var dlg=new Microsoft.Win32.OpenFileDialog {Title="选择原始总包，只修复已识别的发行文件",Filter="时空深渊 ZIP|*.zip",CheckFileExists=true};
        if(dlg.ShowDialog(Window)==true) Begin(dlg.FileName);
    }
    private void Cancel(){
        active.Cancel();primary.Content="正在停止…";primary.IsEnabled=false;
    }
    private void Failed(Exception e){
        var agg=e as AggregateException;
        if(agg!=null)e=agg.Flatten().InnerExceptions.First();
        bool cancel=e is OperationCanceledException;
        broken=e is Broken?((Broken)e).Damage:null;
        repair.Visibility=broken!=null?Visibility.Visible:Visibility.Collapsed;
        state.Text=cancel?"已暂停，可以继续":broken!=null?"需要修复随包文件":"准备暂时中断";
        string msg=cancel?"已经确认完整的文件会保留，下次会从缺少的项目继续。":e.Message;
        if (e is UnauthorizedAccessException)msg="当前目录无法写入。请完整解压到自己的普通文件夹，例如 D:\\UT。";
        if (e is PathTooLongException)msg="路径过长。请先把整包解压到 D:\\UT 等短目录。";
        detail.Text=msg.Length>82?msg.Substring(0,79)+"…":msg;
        percent.Text="";track.Visibility=Visibility.Collapsed;hint.Visibility=Visibility.Visible;
        hint.Text=broken!=null?"修复时会保留原文件副本，存档不会被替换。":cancel?"暂时关闭这个窗口也没关系。":"可重试。详细原因见 "+(server?"本机服务端":@"Play\Forge")+" 里的「准备记录.txt」。";
        Write(msg);
        primary.Content=cancel?"继续准备":"重试";
    }
    private async void Begin(string zip){
        if(active!=null)return;
        active=new CancellationTokenSource();
        CancellationToken token=active.Token;
        source.IsEnabled=false;repair.Visibility=Visibility.Collapsed;
        primary.Content="暂停准备";primary.IsDefault=false;
        report=new Report(0,"准备开始","正在确认目录");
        Paint(report);progress.Start();
        try{
            var h=new Helper(root,r=>report=r,Write,token);
            h.Source(chosen);h.Defaults();
            Write("开始  "+Helper.Edition);
            await Task.Run(()=>{
                if(zip!=null)h.Restore(zip,broken);
                h.Run();
            },token);
            token.ThrowIfCancellationRequested();
            Paint(report);
            if(h.Waiting>0)await Task.Delay(1350,token);
            if(server)h.StartServer();else h.StartPCL();
            closing=true;
        }catch(Exception e){Failed(e);}
        finally{
            progress.Stop();active.Dispose();active=null;
            source.IsEnabled=true;primary.IsEnabled=true;primary.IsDefault=true;
            if(closing)Window.Close();
        }
    }
    [STAThread]
    public static void Main(){
        try{
            string dir=AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\');
            if(Helper.Server)dir=Directory.GetParent(dir).FullName;
            if(!Directory.Exists(Path.Combine(dir,"Play"))||!Directory.Exists(Path.Combine(dir,@"Play\.minecraft"))) {
                MessageBox.Show("请先在 ZIP 文件上右键选择「全部解压」，再打开解压后的文件夹双击启动。\n启动入口需要与 Play 文件夹放在一起。","请先解压时空深渊");
                return;
            }
            string key;
            using(var hash=System.Security.Cryptography.SHA256.Create())
                key=BitConverter.ToString(hash.ComputeHash(Encoding.UTF8.GetBytes(dir.ToLowerInvariant()+Product.Mode))).Replace("-","").Substring(0,20);
            bool fresh;
            using(var guard=new Mutex(true,@"Local\UTPrep-"+key,out fresh)){
                if(!fresh){MessageBox.Show("准备工具已在运行，请回到原来的窗口。","时空深渊");return;}
                var h=new Helper(dir,null,null,CancellationToken.None);
                bool inspect=(System.Windows.Input.Keyboard.Modifiers&System.Windows.Input.ModifierKeys.Shift)!=0;
                if(!Helper.Server&&!inspect&&h.QuickReady()){h.StartPCL();return;}
                var app=new Application();
                var page=new Desk(dir);
                if(h.WasReady&&!Helper.Server) {
                    page.state.Text="重新检查游戏文件";
                    page.detail.Text="核对版本、模组与官方运行文件。已有的存档、按键和个人设置将保留。";
                }
                app.Run(page.Window);
            }
        }catch(Exception e){MessageBox.Show("暂时无法启动。请确认已经完整解压，路径可写且符合要求。\n\n"+e.Message,"时空深渊",MessageBoxButton.OK,MessageBoxImage.Information);}
    }
}
