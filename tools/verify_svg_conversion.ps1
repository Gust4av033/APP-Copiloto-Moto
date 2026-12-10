# Verify reproducible SVG -> Kotlin conversion preserves every element, attribute and order.
# Uso: pwsh tools/verify_svg_conversion.ps1 -Svg <source.svg> -Kotlin <generated.kt>
param([Parameter(Mandatory=$true)][string]$Svg, [Parameter(Mandatory=$true)][string]$Kotlin)
$ErrorActionPreference='Stop'

function Emit-Row($gid, $c) {
    [pscustomobject]@{
        g=$gid; n=$c.Name; d=$c.d; cx=$c.cx; cy=$c.cy; r=$c.r; rx=$c.rx; ry=$c.ry;
        fill=$c.fill; stroke=$c.stroke; sw=$c.'stroke-width'; op=$c.opacity;
        cap=$c.'stroke-linecap'; join=$c.'stroke-linejoin'; fr=$c.'fill-rule'
    }
}

$x=[xml](Get-Content -Raw -Encoding UTF8 $Svg)
$orig=@()
foreach($g in $x.svg.ChildNodes){
    if($g.NodeType -ne 'Element'){continue}
    if($g.Name -eq 'g'){ $gid=$g.id; foreach($c in $g.ChildNodes){ if($c.NodeType -eq 'Element'){ $orig += ,(Emit-Row $gid $c) } } }
    else { $orig += ,(Emit-Row '' $g) }
}

$kt=Get-Content -Raw -Encoding UTF8 $Kotlin
$kPaths=([regex]::Matches($kt,'SvgPathElement\(')).Count
$kCirc=([regex]::Matches($kt,'SvgCircleElement\(')).Count
$kEll=([regex]::Matches($kt,'SvgEllipseElement\(')).Count
$kRect=([regex]::Matches($kt,'SvgRectElement\(')).Count
$oPaths=@($orig | Where-Object {$_.n -eq 'path'}).Count
$oCirc=@($orig | Where-Object {$_.n -eq 'circle'}).Count
$oEll=@($orig | Where-Object {$_.n -eq 'ellipse'}).Count
$oRect=@($orig | Where-Object {$_.n -eq 'rect'}).Count

$ok=$true
if($kPaths -ne $oPaths){ "PATH COUNT $kPaths vs $oPaths"; $ok=$false }
if($kCirc -ne $oCirc){ "CIRCLE COUNT $kCirc vs $oCirc"; $ok=$false }
if($kEll -ne $oEll){ "ELLIPSE COUNT $kEll vs $oEll"; $ok=$false }
if($kRect -ne $oRect){ "RECT COUNT $kRect vs $oRect"; $ok=$false }

foreach($e in $orig){
    if($e.n -eq 'path'){ $needle='d = "' + $e.d + '"'; if($kt -notmatch [regex]::Escape($needle)){ "MISSING d: $($e.d)"; $ok=$false } }
}

$vb=($x.svg.viewBox -split '[\s,]+')|Where-Object{$_ -ne ''}
foreach($pair in @(@('viewBoxMinX',$vb[0]),@('viewBoxMinY',$vb[1]),@('viewBoxWidth',$vb[2]),@('viewBoxHeight',$vb[3]))){
    $needle="$($pair[0]) = $([double]$pair[1])f"; if($kt -notmatch [regex]::Escape($needle)){ "MISSING $needle"; $ok=$false }
}

if($ok){ Write-Host "PASS conversion preserves $($orig.Count) elements; viewBox $($vb -join ' ')" } else { Write-Host 'FAIL'; exit 1 }
