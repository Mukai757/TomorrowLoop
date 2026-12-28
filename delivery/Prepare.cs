// This is a first-run assistant for the player's own installation. It is not a launcher.
// It does not handle accounts, inspect other launchers' profiles or select a login method.
using System;
using System.Collections.Generic;
using System.Collections.Concurrent;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Diagnostics;
using System.Runtime.InteropServices;

internal sealed class Row {
    public readonly string Kind, Key, Hash, Url, Cache;
    public readonly long Length;
    public Row(string line) {
        string[] a=line.TrimEnd('\r').Split('\t');
        if (a.Length!=6) throw new InvalidDataException("内置清单损坏");
        Kind=a[0]; Key=a[1]; Length=long.Parse(a[2]); Hash=a[3]; Url=a[4]; Cache=a[5];
    }
    public bool Local { get {return Url==""&&Kind!="made"&&Kind!="modcopy"&&Kind!="toolcopy";} }
    public bool Ready(string filename, bool exact) {
        var x=new FileInfo(filename);
        return x.Exists&&x.Length==Length&&(!exact||Helper.Sha(filename)==Hash);
    }
}
internal class Broken : Exception {
    public readonly List<Row> Damage;
    public Broken(IEnumerable<Row> damage) : base("请用原始总包恢复缺少或不匹配的文件。") {Damage=damage.ToList();}
    public override string Message { get {
        string name=Path.GetFileName(Damage[0].Key);
        if (Damage.Count>24) return "有 "+Damage.Count+" 个文件未就位。请先完整解压总包，再从解压目录启动。";
        return "有 "+Damage.Count+" 个文件未就位，例如 "+name+"。选择原始总包即可修复。";
    }}
}
internal sealed class Report {
    public readonly int Value;
    public readonly string Title, Detail;
    public Report(int value,string title,string detail){Value=value;Title=title;Detail=detail;}
}
internal class Helper {
    public static bool Server { get{return Product.Mode==2;} }
    public static string Edition {get{ return Server?"明日环线 · 本机服务端":Product.Name; }}
    public readonly string Root, Play, Game, MC, Marker, Java, Store, Pcl;
    public readonly Row[] Rows;
    public readonly CancellationToken Token;
    private readonly Action<Report> show;
    private readonly Action<string> log;
    private readonly List<string> sources = new List<string>();
    private readonly List<string> jarCandidates=new List<string>();
    public bool AllowInternet=true;
    public long LocalBytes, NetworkBytes;
    public int Fetched, Reused, Repaired, Waiting;
    public bool WasReady { get {return File.Exists(Marker);} }
    public string TitleFolder {get{return Server?Path.Combine(Root,Product.ServerDir):Root;}}
    public static Stream Resource(string name){
        return Assembly.GetExecutingAssembly().GetManifestResourceStream(name);
    }
    public static string Sha(string file){
        using (var h=SHA256.Create()) using(var input=File.OpenRead(file)) {
            return BitConverter.ToString(h.ComputeHash(input)).Replace("-","").ToLowerInvariant();
        }
    }
    public static string Size(long b){
        if (b<1024) return b+" B";
        if (b<1024*1024) return (b/1024.0).ToString("0.#")+" KiB";
        return (b/1048576.0).ToString("0.#")+" MiB";
    }
    public static string At(string parent,string relative){
        string start=Path.GetFullPath(parent).TrimEnd(Path.DirectorySeparatorChar)+Path.DirectorySeparatorChar;
        string p=Path.GetFullPath(Path.Combine(start,relative.Replace('/','\\')));
        if (!p.StartsWith(start,StringComparison.OrdinalIgnoreCase)) throw new InvalidDataException("目录范围错误。");
        return p;
    }
    public string Target(Row r){return At(Root,r.Key);}
    public Helper(string folder,Action<Report> status, Action<string> write,CancellationToken token) {
        Root=Path.GetFullPath(folder).TrimEnd('\\');
        Play=At(Root,"Play"); MC=At(Play,".minecraft");
        Game=At(MC,"versions/"+Product.Id);
        Store=Server?At(Root,Product.ServerDir):At(Play,"Forge");
        Marker=At(Store,".ut-ready-1");
        Java=At(Game,"Java17/bin/java.exe");
        Pcl=At(Play,"Plain Craft Launcher 2.exe");
        Token=token;show=status??(x=>{});log=write??(m=>{});
        using(var read=new StreamReader(Resource("checks"),Encoding.UTF8))
            Rows=read.ReadToEnd().Split(new[]{'\n'},StringSplitOptions.RemoveEmptyEntries).Select(l=>new Row(l)).ToArray();
        if (Rows.GroupBy(r=>r.Key,StringComparer.OrdinalIgnoreCase).Any(g=>g.Count()>1))
            throw new InvalidDataException("清单有重复项。");
        ServicePointManager.SecurityProtocol=SecurityProtocolType.Tls12;
        ServicePointManager.DefaultConnectionLimit=16;
        ServicePointManager.Expect100Continue=false;
    }
    public void Source(string folder){
        if (String.IsNullOrWhiteSpace(folder)||!Directory.Exists(folder))return;
        folder=Path.GetFullPath(folder).TrimEnd('\\');
        if (Directory.Exists(Path.Combine(folder,".minecraft"))) folder=Path.Combine(folder,".minecraft");
        else if (Directory.Exists(Path.Combine(folder,@"Play\.minecraft"))) folder=Path.Combine(folder,@"Play\.minecraft");
        else if (Path.GetFileName(folder).Equals("versions",StringComparison.OrdinalIgnoreCase)) folder=Directory.GetParent(folder).FullName;
        else if (Directory.GetParent(folder)!=null&&Directory.GetParent(folder).Name.Equals("versions",StringComparison.OrdinalIgnoreCase))folder=Directory.GetParent(folder).Parent.FullName;
        if (!Directory.Exists(folder)||sources.Contains(folder,StringComparer.OrdinalIgnoreCase))return;
        sources.Add(folder);
        // Only consider direct version-named jar files. Never inspect launch profiles, worlds or logs.
        try {
            string versions=At(folder,"versions");
            if (Directory.Exists(versions))foreach(string d in Directory.GetDirectories(versions)){
                string candidate=Path.Combine(d,Path.GetFileName(d)+".jar");
                if(File.Exists(candidate))jarCandidates.Add(candidate);
            }
        }catch(IOException){}catch(UnauthorizedAccessException){}
    }
    public void Defaults(){
        Source(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),".minecraft"));
        var par=Directory.GetParent(Root);
        if(par!=null) Source(Path.Combine(par.FullName,Product.Other,"Play",".minecraft"));
    }
    private void ReportNow(int p,string title,string d){show(new Report(p,title,d));}
    private void EnsureWritable(string p) {
        string dir=Path.GetDirectoryName(p);
        if (dir.Length<Root.Length||!dir.StartsWith(Root,StringComparison.OrdinalIgnoreCase)) throw new IOException("文件不在解压目录内。");
        for(var d=new DirectoryInfo(dir);d!=null&&d.FullName.Length>Root.Length;d=d.Parent) {
            if(d.Exists&&(d.Attributes&FileAttributes.ReparsePoint)!=0)
                throw new IOException("请在本地普通文件夹内使用，目录中含有重定向。");
        }
        Directory.CreateDirectory(dir);
        if(File.Exists(p)&&(File.GetAttributes(p)&FileAttributes.ReparsePoint)!=0)
            throw new IOException("本地文件含有重定向，请重新解压。");
    }
    private void PutVerified(Row r, Stream input,string dest) {
        Token.ThrowIfCancellationRequested();
        EnsureWritable(dest);
        string temp=Path.Combine(Path.GetDirectoryName(dest),"ut-"+Guid.NewGuid().ToString("N").Substring(0,13)+".part");
        try {
            using(FileStream output=new FileStream(temp,FileMode.CreateNew,FileAccess.Write,FileShare.None)){
                byte[] buf=new byte[65536]; long length=0;int read;
                while((read=input.Read(buf,0,buf.Length))>0) {
                    Token.ThrowIfCancellationRequested();
                    length+=read;if(length>r.Length)throw new InvalidDataException("长度超出清单。");
                    output.Write(buf,0,read);
                }
                if(length!=r.Length)throw new InvalidDataException("文件接收不完整。");
            }
            if(!r.Ready(temp,true))throw new InvalidDataException("内容校验不一致。");
            Token.ThrowIfCancellationRequested();
            if(File.Exists(dest)){
                if(r.Ready(dest,true)) return;
                string prior=Path.Combine(Path.GetDirectoryName(dest),"original-"+Guid.NewGuid().ToString("N").Substring(0,12)+".bak");
                // Preserve the player's previous file. Never delete a save or an unknown file.
                try {File.Replace(temp,dest,prior);}
                catch(PlatformNotSupportedException) {BackupAndMove(temp,dest,prior);}
                catch(IOException) {
                    if(File.Exists(dest)&&File.Exists(temp)&&!File.Exists(prior))BackupAndMove(temp,dest,prior);
                    else throw;
                }
                log("已保留之前的文件 "+r.Key+" → "+Path.GetFileName(prior));
            }else File.Move(temp,dest);
        } finally { if(File.Exists(temp))File.Delete(temp); }
    }
    private static void BackupAndMove(string temp,string dest,string prior){
        File.Move(dest,prior);
        try{File.Move(temp,dest);}catch{if(!File.Exists(dest))File.Move(prior,dest);throw;}
    }
    public void Restore(string originalZip,List<Row> damage) {
        int n=0;
        using(var archive=ZipFile.OpenRead(originalZip)){
            foreach(var r in damage) {
                if(!r.Local) throw new InvalidOperationException("项目没有收录在总包。");
                string key=(Product.Mode==0?"01 独立模组":"02 整合包")+"/"+r.Key;
                var entry=archive.GetEntry(key);
                if(entry==null||entry.Length!=r.Length) throw new InvalidDataException("所选文件不是这一版三合一总包。请检查 ZIP 文件名。");
                ReportNow(++n*100/damage.Count,"从总包恢复文件",Path.GetFileName(r.Key));
                using(Stream stream=entry.Open())PutVerified(r,stream,Target(r));
                Repaired++;
            }
        }
    }
    public static void ValidatePath(string root) {
        if (root.Length>109) throw new IOException("路径过长。请完整解压到较短的位置，例如 D:\\UT，再双击启动。");
        if (root.IndexOfAny(new[]{'!',';','#','%','+','$'})>=0)
            throw new IOException("此路径含有 Java 或 PCL 不兼容的符号。请将文件夹移至 D:\\UT 等简单路径。");
        if(root.StartsWith(@"\\",StringComparison.Ordinal))throw new IOException("请先把整个文件夹解压到本地磁盘。");
    }
    private void ValidateFixed(bool first){
        ReportNow(1,"检查随包文件","确认模组、Java 17 和 Forge 安装器完整");
        var bad=new ConcurrentBag<Row>();
        Row[] check=Rows.Where(r=>r.Local || r.Kind=="modcopy").ToArray();
        var task=new ParallelOptions{MaxDegreeOfParallelism=3,CancellationToken=Token};
        int done=0;
        Parallel.ForEach(check,task,r=>{
            string path=Target(r);
            bool mutable=r.Kind=="setting";
            bool isPreference=r.Key.EndsWith("/PCL.ini")||r.Key.EndsWith("/PCL/Setup.ini")||r.Key.EndsWith("/options.txt");
            bool test=!mutable||(!File.Exists(path) && first)||(first&&!isPreference);
            if (r.Kind=="modcopy"){
                if(!r.Ready(path,true)) {
                    string src=At(Root,r.Cache);
                    if(!r.Ready(src,true))bad.Add(new Row("mod\t"+r.Cache+"\t"+r.Length+"\t"+r.Hash+"\t\t"));
                }
            }else if(test&&!r.Ready(path,true))bad.Add(r);
            if(Interlocked.Increment(ref done)%70==0)ReportNow(1+done*10/check.Length,"检查随包文件",done+" / "+check.Length+"    ·    文件均从本地读取");
        });
        if(bad.Count>0)throw new Broken(bad.OrderBy(r=>r.Key));
        if (Server && !first) {
            // The helper is deliberately local only. Never change or expose a player's existing server.
            var settings=File.ReadAllLines(At(Store,"server.properties"),Encoding.UTF8).Where(x=>!x.StartsWith("#")).Select(x=>x.Trim()).ToArray();
            if(settings.Count(x=>x.StartsWith("server-ip="))!=1||!settings.Contains("server-ip=127.0.0.1")||
               settings.Count(x=>x.StartsWith("online-mode="))!=1||!settings.Contains("online-mode=true"))
                throw new IOException("此快捷入口只支持原有的本机监听和正版验证。配置已改变，请检查 server.properties。");
        }
        log("本地检查完成 "+check.Length+" 项");
    }
    private bool FindLocal(Row r) {
        string to=Target(r);
        if (r.Ready(to,true))return true;
        IEnumerable<string> choices=sources.Select(x=>At(x,r.Cache));
        if(r.Cache=="versions/1.20.1/1.20.1.jar")choices=choices.Concat(jarCandidates);
        if(r.Cache=="versions/1.20.1/1.20.1.json"){
            choices=choices.Concat(jarCandidates.Select(x=>Path.ChangeExtension(x,".json")));
            choices=choices.Concat(sources.Where(x=>Path.GetFileName(x).Equals(".minecraft",StringComparison.OrdinalIgnoreCase)&&Directory.GetParent(x)!=null)
               .Select(x=>At(Directory.GetParent(x).FullName,"Forge/vanilla.json")));
        }
        foreach(string file in choices) {
            bool good=false;
            try {good=r.Ready(file,true);} catch (IOException){} catch(UnauthorizedAccessException){}
            if(!good)continue;
            using(var src=File.OpenRead(file))PutVerified(r,src,to);
            Interlocked.Add(ref LocalBytes,r.Length);Interlocked.Increment(ref Reused);
            return true;
        }
        return false;
    }
    private void Fetch(Row r) {
        if(!AllowInternet)throw new IOException("未启用联网。");
        var uri=new Uri(r.Url);
        if(uri.Scheme!="https"||!new[]{"piston-meta.mojang.com","piston-data.mojang.com","libraries.minecraft.net","resources.download.minecraft.net"}.Contains(uri.Host))
            throw new IOException("文件源不在内置许可列表里。");
        int attempts=r.Kind=="asset"?2:3;
        for(int k=0;k<attempts;k++){
            Token.ThrowIfCancellationRequested();
            try{
                var req=WebRequest.CreateHttp(uri);
                req.Method="GET";req.AllowAutoRedirect=false;req.Timeout=24000;
                req.ReadWriteTimeout=35000;req.KeepAlive=true;
                req.UserAgent="UnderneathTime-Player-Setup/1.0 (+Windows; Minecraft 1.20.1)";
                using(Token.Register(()=>req.Abort()))
                using(var res=(HttpWebResponse)req.GetResponse())
                using(var file=res.GetResponseStream()) {
                    if (res.StatusCode!=HttpStatusCode.OK||file==null)throw new IOException("上游响应异常。");
                    PutVerified(r,file,Target(r));
                }
                Interlocked.Increment(ref Fetched);Interlocked.Add(ref NetworkBytes,r.Length);
                return;
            }catch(Exception e){
                Token.ThrowIfCancellationRequested();
                if(!(e is IOException||e is WebException||e is InvalidDataException))throw;
                if(k+1==attempts)throw;
                if(Token.WaitHandle.WaitOne(450*(k+1)))Token.ThrowIfCancellationRequested();
            }
        }
    }
    private void GetFiles(IEnumerable<Row> list,int begin,int end,bool optional){
        var items=list.ToArray(); if(items.Length==0)return;
        var bad=new ConcurrentBag<Row>();int n=0;
        int boundary=begin+Math.Max(1,(end-begin)/4);
        ReportNow(begin,"查找可复用的官方文件",optional?"比对已有的资源和声音":"只核对版本文件与运行依赖，不读取个人资料");
        var opts=new ParallelOptions{MaxDegreeOfParallelism=4,CancellationToken=Token};
        Parallel.ForEach(items,opts,r=>{
            if(!FindLocal(r))bad.Add(r);
            int done=Interlocked.Increment(ref n);
            if(done%80==0)ReportNow(begin+(boundary-begin)*done/items.Length,"复用已有游戏文件",done+" / "+items.Length+"    ·    已复用 "+Size(Interlocked.Read(ref LocalBytes)));
        });
        if(bad.Count==0){ReportNow(end,"本地资源已齐备","已复用 "+Size(LocalBytes));return;}
        long total=bad.Sum(r=>r.Length),actual=0;
        int errors=0,ok=0;
        var failures=new ConcurrentQueue<Row>();
        string caption=optional?"补齐原版资源与声音":"从官方获取缺少的游戏文件";
        ReportNow(boundary,caption,"共 "+bad.Count+" 个文件    ·    "+Size(total)+"    ·    已完成的会保留");
        opts.MaxDegreeOfParallelism=optional?10:4;
        Parallel.ForEach(bad.OrderByDescending(x=>x.Length),opts,r=>{
            if (Volatile.Read(ref errors)>=(optional?8:3)) {failures.Enqueue(r);return;}
            try{
                Fetch(r);
                int i=Interlocked.Increment(ref ok);
                long have=Interlocked.Add(ref actual,r.Length);
                if (i%5==0||bad.Count<50||r.Length>1024*1024)
                    ReportNow(boundary+(int)((end-boundary)*have/total),caption,Size(have)+" / "+Size(total)+"    ·    "+i+" / "+bad.Count+" 个文件");
            }catch(OperationCanceledException){throw;}
            catch(Exception ex){
                if(!(ex is IOException||ex is WebException||ex is InvalidDataException)) throw;
                failures.Enqueue(r);
                if(Interlocked.Increment(ref errors)<=8)log("获取失败 "+r.Cache+" "+ex.Message);
            }
        });
        if(!failures.IsEmpty){
            Row missed;failures.TryPeek(out missed);
            if(optional) {Waiting+=failures.Count;log("待由 PCL 补全的原版资源 "+Waiting);}
            else throw new IOException("未能取得 "+Path.GetFileName(missed.Cache)+"。请检查网络后重试，或选择已有 1.20.1 的 .minecraft 文件夹。已完成的会保留。");
        }
    }
    private void ServerFiles() {
        int count=0;
        foreach(var r in Rows.Where(x=>x.Kind=="toolcopy"||x.Kind=="modcopy")) {
            if(!r.Ready(Target(r),true)) {
                string from=At(Root,r.Cache);
                using(var src=File.OpenRead(from))PutVerified(r,src,Target(r));
            }
            if(++count%10==0) ReportNow(12+count*5/178,"准备本机联机文件","只复制本机服务端需要的模组与依赖");
        }
    }
    private void Install() {
        var made=Rows.Where(x=>x.Kind=="made").ToArray();
        if(made.All(r=>r.Ready(Target(r),true))) {
            ReportNow(61,"Forge 已就位","现有文件通过验证");
            return;
        }
        // A dedicated, disposable Forge staging folder, isolated from the player's launcher and saves.
        string folder="new-"+Guid.NewGuid().ToString("N").Substring(0,12);
        string work=At(Play,"Forge/"+folder);
        if(Directory.Exists(work))throw new IOException("临时目录冲突，请重试。");
        EnsureWritable(At(work,"launcher_profiles.json"));
        try {
        ReportNow(33,"准备 Forge 47.4.10","正在创建独立的临时安装目录");
        foreach(var r in Rows.Where(x=>x.Kind=="forge"||x.Kind=="base")){
            string rel=r.Kind=="forge"?r.Key.Substring("Play/.minecraft/".Length):r.Cache;
            string dest=At(work,rel);
            Directory.CreateDirectory(Path.GetDirectoryName(dest));
            File.Copy(Target(r),dest);
        }
        if(!Server) File.WriteAllText(At(work,"launcher_profiles.json"),"{\"profiles\":{}}",Encoding.ASCII);
        string destJar=At(work,"installer.jar");
        File.Copy(At(Play,"Forge/installer.jar"),destJar);
        var tail=new Queue<string>();
        string arg="-Djava.awt.headless=true -Dfile.encoding=UTF-8 -Xmx1800m -jar installer.jar --offline "+(Server?"--installServer":"--installClient")+" .";
        var psi=new ProcessStartInfo(Java,arg) {WorkingDirectory=work,UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true,StandardOutputEncoding=Encoding.UTF8,StandardErrorEncoding=Encoding.UTF8};
        var watch=Stopwatch.StartNew();
        using(var proc=new Process{StartInfo=psi}){
            DataReceivedEventHandler receive=(o,e)=>{if(!String.IsNullOrEmpty(e.Data))lock(tail){tail.Enqueue(e.Data);if(tail.Count>12)tail.Dequeue();}};
            proc.OutputDataReceived+=receive;proc.ErrorDataReceived+=receive;
            proc.Start();proc.BeginOutputReadLine();proc.BeginErrorReadLine();
            bool passed=false;
            try{
                while(!proc.WaitForExit(320)){
                    Token.ThrowIfCancellationRequested();
                    int sec=(int)watch.Elapsed.TotalSeconds;
                    if(sec>=720)throw new IOException("Forge 等待超时。请检查磁盘空间，然后重试。");
                    ReportNow(35+Math.Min(23,sec/2),"正在本机安装 Forge 47.4.10","已用 "+sec+" 秒    ·    首次运行需要一些时间");
                }
                proc.WaitForExit();
                passed=proc.ExitCode==0;
            }finally{
                if(!proc.HasExited){proc.Kill();proc.WaitForExit();}
                if(!passed)lock(tail){ foreach(string t in tail)log(t); }
            }
            if(!passed)throw new IOException("Forge 安装未完成。请将文件夹放在较短的本地路径后重试。详情见「准备记录.txt」。");
        }
        foreach(var r in made){
            Token.ThrowIfCancellationRequested();
            string output=At(work,r.Cache);
            if(!r.Ready(output,true))throw new InvalidDataException("安装产物不匹配，未使用文件 "+Path.GetFileName(output));
            if(!r.Ready(Target(r),true))using(var src=File.OpenRead(output))PutVerified(r,src,Target(r));
        }
        log("Forge 安装和产物校验成功 "+made.Length+" 项");
        ReportNow(61,"Forge 安装成功","已核对生成的运行库");
        } finally {
        // Work was created by this run alone. Remove no pre-existing files or directories.
        try {
            if (Path.GetDirectoryName(work)==At(Play,"Forge") && Path.GetFileName(work)==folder && folder.StartsWith("new-") && Directory.Exists(work)) Cleanup(work);
        } catch (Exception) {log("临时安装文件被占用，已保留。");}
        }
    }
    private static void Cleanup(string folder){
        if((File.GetAttributes(folder)&FileAttributes.ReparsePoint)!=0)return;
        foreach(string file in Directory.GetFiles(folder))
            if((File.GetAttributes(file)&FileAttributes.ReparsePoint)==0)File.Delete(file);
        foreach(string sub in Directory.GetDirectories(folder))Cleanup(sub);
        Directory.Delete(folder,false);
    }
    [DllImport("kernel32.dll")] private static extern bool GetPhysicallyInstalledSystemMemory(out ulong kilobytes);
    private void Memory() {
        if(Server)return;
        string ini=At(Game,"PCL/Setup.ini");
        Row expected=Rows.First(r=>r.Key.EndsWith("/"+Product.Id+"/PCL/Setup.ini"));
        if(!expected.Ready(ini,true))return;
        ulong kb = 0;
        if(!GetPhysicallyInstalledSystemMemory(out kb)||kb<1024*1024)return;
        ulong gb=kb/(1024*1024);
        int heap=Product.Mode==0?(gb>=8?4:3):(gb>=16?8:gb>=12?6:4);
        string s=File.ReadAllText(ini,Encoding.UTF8).Replace("VersionRamType:0","VersionRamType:1\r\nVersionRamCustom:"+(9+heap*2));
        File.WriteAllText(ini,s,new UTF8Encoding(true));
        log("建议内存 "+heap+" GiB，可在 PCL 的实例设置中调整");
    }
    public void Run() {
        ValidatePath(Root);
        bool first=!WasReady;
        ValidateFixed(first);
        if (Server)ServerFiles();
        GetFiles(Rows.Where(r=>r.Kind=="base"||r.Kind=="mc"),Server?18:12,32,false);
        Token.ThrowIfCancellationRequested();
        Install();
        if(!Server)GetFiles(Rows.Where(r=>r.Kind=="asset"||r.Kind=="index"),62,98,true);
        Token.ThrowIfCancellationRequested();
        EnsureWritable(Marker);
        File.WriteAllText(Marker,"UT "+Product.Id+" 1.20.1 / 47.4.10\r\n",Encoding.ASCII);
        if(first)Memory();
        log("复用 "+Reused+" 项 "+Size(LocalBytes)+"，从官方补齐 "+Fetched+" 项 "+Size(NetworkBytes)+"。");
        ReportNow(100,Server?"本机服务端准备完成":"准备完成",Waiting>0?"剩余 "+Waiting+" 个原版资源交给 PCL 自动补全。":"所有必需文件均已核对。");
    }
    public bool QuickReady(){
        if(!WasReady)return false;
        return Rows.Where(r=>r.Kind!="setting"&&r.Kind!="asset").All(r=>r.Ready(Target(r),r.Kind=="pcl"||r.Kind=="version"||r.Kind=="binary"||r.Kind=="mod"||r.Kind=="modcopy"||r.Kind=="made"||r.Kind=="base"||r.Kind=="mc"||r.Kind=="java"));
    }
    public void StartPCL(){
        if (Server)throw new InvalidOperationException();
        ValidatePath(Root);
        if(!Rows.Single(r=>r.Kind=="pcl").Ready(Pcl,true)) throw new IOException("PCL 文件已变化，请先检查启动器版本。");
        Process.Start(new ProcessStartInfo(Pcl){WorkingDirectory=Play,UseShellExecute=true});
    }
    public void StartServer(){
        if(!Server)throw new InvalidOperationException();
        ValidatePath(Root);
        string props=At(Store,"server.properties");
        if(!File.Exists(props))throw new IOException("缺少 server.properties。");
        var cfg=File.ReadAllLines(props,Encoding.UTF8).Select(s=>s.Trim()).ToList();
        if(!cfg.Contains("server-ip=127.0.0.1")||!cfg.Contains("online-mode=true")||
           cfg.Count(s=>s.StartsWith("server-ip"))!=1||cfg.Count(s=>s.StartsWith("online-mode"))!=1)
            throw new IOException("该入口只适用于本机回环地址，以及开启正版验证的服务端。");
        const string args="-Xms1G -Xmx5G @libraries/net/minecraftforge/forge/1.20.1-47.4.10/win_args.txt nogui";
        Process.Start(new ProcessStartInfo(Java,args){WorkingDirectory=Store,UseShellExecute=true});
    }
}
