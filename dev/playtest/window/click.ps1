param([int]$TargetPid,[string]$Do,[int]$X=0,[int]$Y=0)
Add-Type @'
using System;using System.Text;using System.Runtime.InteropServices;
public class C{ public delegate bool P(IntPtr h,IntPtr l);
[DllImport("user32.dll")]public static extern bool SetProcessDpiAwarenessContext(IntPtr v);
[DllImport("user32.dll")]public static extern bool EnumWindows(P p,IntPtr l);
[DllImport("user32.dll")]public static extern uint GetWindowThreadProcessId(IntPtr h,out uint p);
[DllImport("user32.dll")]public static extern bool IsWindowVisible(IntPtr h);
[DllImport("user32.dll",CharSet=CharSet.Unicode)]public static extern int GetClassName(IntPtr h,StringBuilder s,int n);
[DllImport("user32.dll")]public static extern bool PostMessage(IntPtr h,uint m,IntPtr w,IntPtr l);
[DllImport("user32.dll")]public static extern bool GetClientRect(IntPtr h,out R r);
public struct R{public int l,t,r,b;} }
'@
[void][C]::SetProcessDpiAwarenessContext([IntPtr](-4))
$script:h=[IntPtr]::Zero
[void][C]::EnumWindows({param($w,$l) $p=0;[void][C]::GetWindowThreadProcessId($w,[ref]$p); if($p -eq $TargetPid -and [C]::IsWindowVisible($w)){$s=New-Object Text.StringBuilder 99;[void][C]::GetClassName($w,$s,99); if("$s" -like 'SunAwtFrame*'){$script:h=$w}}; $true},[IntPtr]::Zero)
if($h -eq [IntPtr]::Zero){"no window";exit}
$r=New-Object C+R;[void][C]::GetClientRect($h,[ref]$r)
if($Do -eq 'close'){[void][C]::PostMessage($h,0x10,[IntPtr]::Zero,[IntPtr]::Zero);"closed"}
# X and Y count from the bottom right corner of the client area
if($Do -eq 'click'){$at=[IntPtr]((($r.b-$Y) -shl 16) -bor ($r.r-$X)); foreach($m in 0x200,0x201,0x202){$k=0;if($m -eq 0x201){$k=1};[void][C]::PostMessage($h,$m,[IntPtr]$k,$at);Start-Sleep -m 60};"clicked in $($r.r)x$($r.b)"}
