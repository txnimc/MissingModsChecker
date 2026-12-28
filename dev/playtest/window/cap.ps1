param([int]$TargetPid,[string]$Out)
Add-Type -AssemblyName System.Drawing
Add-Type @'
using System;using System.Text;using System.Runtime.InteropServices;
public class W{ public delegate bool P(IntPtr h,IntPtr l);
[DllImport("user32.dll")]public static extern bool SetProcessDpiAwarenessContext(IntPtr v);
[DllImport("user32.dll")]public static extern bool EnumWindows(P p,IntPtr l);
[DllImport("user32.dll")]public static extern uint GetWindowThreadProcessId(IntPtr h,out uint p);
[DllImport("user32.dll")]public static extern bool IsWindowVisible(IntPtr h);
[DllImport("user32.dll",CharSet=CharSet.Unicode)]public static extern int GetClassName(IntPtr h,StringBuilder s,int n);
[DllImport("user32.dll")]public static extern bool PrintWindow(IntPtr h,IntPtr dc,uint f);
[DllImport("user32.dll")]public static extern bool GetWindowRect(IntPtr h,out R r);
[DllImport("dwmapi.dll")]public static extern int DwmGetWindowAttribute(IntPtr h,int a,out int v,int s);
public struct R{public int l,t,r,b;} }
'@
[void][W]::SetProcessDpiAwarenessContext([IntPtr](-4))
$script:h=[IntPtr]::Zero
[void][W]::EnumWindows({param($w,$l) $p=0;[void][W]::GetWindowThreadProcessId($w,[ref]$p); if($p -eq $TargetPid -and [W]::IsWindowVisible($w)){$s=New-Object Text.StringBuilder 99;[void][W]::GetClassName($w,$s,99); if("$s" -like 'SunAwtFrame*'){$script:h=$w}}; $true},[IntPtr]::Zero)
if($h -eq [IntPtr]::Zero){"no window";exit}
$r=New-Object W+R;[void][W]::GetWindowRect($h,[ref]$r);$d=0;[void][W]::DwmGetWindowAttribute($h,20,[ref]$d,4)
$b=New-Object Drawing.Bitmap ($r.r-$r.l),($r.b-$r.t);$g=[Drawing.Graphics]::FromImage($b);$dc=$g.GetHdc();[void][W]::PrintWindow($h,$dc,2);$g.ReleaseHdc($dc);$b.Save($Out)
"captured $($b.Width)x$($b.Height) dark=$d"
