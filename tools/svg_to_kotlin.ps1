# Reproducible SVG -> Kotlin converter for Mi Moto artwork (subset; no new dependencies).
#
# Uso:
#   pwsh tools/svg_to_kotlin.ps1 -Svg app/src/main/res/raw/hero_ignitor125.svg `
#        -Out app/src/main/java/com/gust4av033/appcopilotomoto/artwork/HeroIgnitor125Svg.kt `
#        -Name HeroIgnitor125SvgVector
#
# Lee el SVG ORIGINAL (fuente editable), valida el subconjunto soportado, y emite Kotlin GENERADO.
# No editar el archivo generado a mano; regenerar con este script. No rasteriza. No red.
# El SVG original no se modifica. Cualquier elemento/atributo no soportado -> error (no se descarta).
param(
    [Parameter(Mandatory = $true)][string]$Svg,
    [Parameter(Mandatory = $true)][string]$Out,
    [Parameter(Mandatory = $true)][string]$Name,
    [string]$Package = 'com.gust4av033.appcopilotomoto.artwork'
)

$ErrorActionPreference = 'Stop'
$src = Get-Content -Raw -Encoding UTF8 $Svg

# ---- reject anything outside the supported subset (never silently drop) ----
$forbiddenPatterns = @(
    '(?i)<script', '(?i)<image', '(?i)<style', '(?i)<filter', '(?i)<foreignObject',
    '(?i)<use\b', '(?i)<text', '(?i)<tspan', '(?i)<defs', '(?i)<symbol', '(?i)<pattern',
    '(?i)<linearGradient', '(?i)<radialGradient', '(?i)<clipPath', '(?i)<mask',
    '(?i)<line\b', '(?i)<polygon', '(?i)<polyline',
    '(?i)\btransform\s*=', '(?i)\bstyle\s*=', '(?i)\b(href|xlink:href)\s*=',
'(?i)\bfill-opacity\s*=', '(?i)\bstroke-opacity\s*=',
    '(?i)<!\[CDATA', '(?i)&#'
)
foreach ($p in $forbiddenPatterns) {
    if ([regex]::IsMatch($src, $p)) { throw "Unsupported SVG feature matching /$p/ in $Svg" }
}
if (-not [regex]::IsMatch($src, '(?i)<svg')) { throw "Not an SVG document: $Svg" }

$xml = [xml]$src
$svgEl = $xml.svg
if ($null -eq $svgEl) { throw "No <svg> root" }
if ($svgEl.xmlns -ne 'http://www.w3.org/2000/svg') { throw "Unexpected namespace $($svgEl.xmlns)" }

$vb = $svgEl.viewBox
if ([string]::IsNullOrWhiteSpace($vb)) { throw "Missing viewBox" }
$vbParts = $vb -split '[\s,]+' | Where-Object { $_ -ne '' }
if ($vbParts.Count -ne 4) { throw "Bad viewBox '$vb'" }
$vbMinX = [float]$vbParts[0]; $vbMinY = [float]$vbParts[1]; $vbW = [float]$vbParts[2]; $vbH = [float]$vbParts[3]

function Esc-K($s) {
    if ($null -eq $s) { return '' }
    $s = $s -replace '\\', '\\'
    $s = $s -replace '"', '\"'
    $s = $s -replace '\$', "`${'`$'}"
    return $s
}
function F($v) {
    $n = [double]$v
    if ([double]::IsNaN($n) -or [double]::IsInfinity($n)) { throw "Bad number '$v'" }
    $s = $n.ToString('R', [System.Globalization.CultureInfo]::InvariantCulture)
    return $s + 'f'
}
function Parse-Color($value, $attrName) {
    if ($null -eq $value -or $value -eq '') { return '0xFF000000L' }   # SVG default fill=black
    if ($value -eq 'none') { return 'null' }
    if ($value -eq 'transparent') { return '0x00000000L' }
    if ($value -match '^#([0-9a-fA-F]{3})$') {
        $h = $Matches[1]; $r = $h[0]; $g = $h[1]; $b = $h[2]
        return ('0xFF' + $r + $r + $g + $g + $b + $b).ToUpper() + 'L'
    }
    if ($value -match '^#([0-9a-fA-F]{6})$') { return ('0xFF' + $Matches[1].ToUpper() + 'L') }
    if ($value -match '^#([0-9a-fA-F]{8})$') {
        $h = $Matches[1]
        return ('0x' + $h.Substring(6, 2) + $h.Substring(0, 6)).ToUpper() + 'L'  # #RRGGBBAA -> 0xAARRGGBB
    }
    throw "Unsupported color '$value' for $attrName"
}

function Map-Cap($v) {
    $x = if ($null -eq $v -or $v -eq '') { 'butt' } else { $v }
    switch ($x.ToLower()) {
        'butt' { 'SvgStrokeCap.BUTT' }
        'round' { 'SvgStrokeCap.ROUND' }
        'square' { 'SvgStrokeCap.SQUARE' }
        default { throw "Unsupported stroke-linecap '$v'" }
    }
}
function Map-Join($v) {
    $x = if ($null -eq $v -or $v -eq '') { 'miter' } else { $v }
    switch ($x.ToLower()) {
        'miter' { 'SvgStrokeJoin.MITER' }
        'round' { 'SvgStrokeJoin.ROUND' }
        'bevel' { 'SvgStrokeJoin.BEVEL' }
        default { throw "Unsupported stroke-linejoin '$v'" }
    }
}
function Map-FillRule($v) {
    $x = if ($null -eq $v -or $v -eq '') { 'nonzero' } else { $v }
    switch ($x.ToLower()) {
        'nonzero' { 'SvgFillRule.NONZERO' }
        'evenodd' { 'SvgFillRule.EVENODD' }
        default { throw "Unsupported fill-rule '$v'" }
    }
}

$supportedElements = @('path', 'circle', 'ellipse', 'rect')
$supportedAttrs = @('id', 'd', 'cx', 'cy', 'r', 'rx', 'ry', 'fill', 'stroke', 'stroke-width',
    'stroke-linecap', 'stroke-linejoin', 'opacity', 'fill-rule', 'stroke-dasharray', 'stroke-dashoffset', 'x', 'y', 'width', 'height', 'rx', 'ry')

function Emit-Style($el) {
    $fillAttr = $el.GetAttribute('fill'); if ($fillAttr -eq '') { $fillAttr = $null }
    $strokeAttr = $el.GetAttribute('stroke'); if ($strokeAttr -eq '') { $strokeAttr = $null }
    if ($null -eq $fillAttr) { $fill = '0xFF000000L' } else { $fill = Parse-Color $fillAttr 'fill' }
    if ($null -eq $strokeAttr -or $strokeAttr -eq 'none') { $stroke = 'null' } else { $stroke = Parse-Color $strokeAttr 'stroke' }
    $sw = $el.GetAttribute('stroke-width'); if ($sw -eq '') { $sw = '1' }
    $op = $el.GetAttribute('opacity'); if ($op -eq '') { $op = '1' }
    $cap = Map-Cap ($el.GetAttribute('stroke-linecap'))
    $join = Map-Join ($el.GetAttribute('stroke-linejoin'))
    # stroke-dasharray: numeros separados por espacios/comas; "none" -> vacio. Nunca se descarta en silencio.
    $dashRaw = $el.GetAttribute('stroke-dasharray')
    $dashKt = 'emptyList()'
    if ($dashRaw -ne '' -and $dashRaw -ne 'none') {
        $nums = $dashRaw -split '[\s,]+' | Where-Object { $_ -ne '' }
        foreach ($n in $nums) { if (-not [double]::TryParse($n, [ref]([double]0))) { throw "Bad stroke-dasharray '$dashRaw'" } }
        $dashKt = 'listOf(' + (($nums | ForEach-Object { F $_ }) -join ', ') + ')'
    }
    $dashOff = $el.GetAttribute('stroke-dashoffset'); if ($dashOff -eq '') { $dashOff = '0' }
    "SvgPaintStyle(fill = $fill, stroke = $stroke, strokeWidth = $(F $sw), strokeLineCap = $cap, strokeLineJoin = $join, opacity = $(F $op), dashArray = $dashKt, dashOffset = $(F $dashOff))"
}

function Check-Attrs($el) {
    foreach ($a in $el.Attributes) {
        if ($a.Name -like 'xmlns*') { continue }
        if ($supportedAttrs -notcontains $a.Name) { throw "Unsupported attribute '$($a.Name)' on <$($el.Name)>" }
    }
}

function Emit-Element($el) {
    Check-Attrs $el
    $id = $el.GetAttribute('id'); $idK = if ($id -eq '') { 'null' } else { '"' + (Esc-K $id) + '"' }
    $style = Emit-Style $el
    switch ($el.Name) {
        'path' {
            $d = $el.GetAttribute('d'); if ($d -eq '') { throw "<path> without d" }
            $fr = Map-FillRule ($el.GetAttribute('fill-rule'))
            "SvgPathElement(id = $idK, d = `"$(Esc-K $d)`", style = $style, fillRule = $fr)"
        }
        'circle' {
            $cx = $el.GetAttribute('cx'); if ($cx -eq '') { $cx = '0' }
            $cy = $el.GetAttribute('cy'); if ($cy -eq '') { $cy = '0' }
            $r = $el.GetAttribute('r'); if ($r -eq '') { throw "<circle> without r" }
            "SvgCircleElement(id = $idK, cx = $(F $cx), cy = $(F $cy), r = $(F $r), style = $style)"
        }
        'ellipse' {
            $cx = $el.GetAttribute('cx'); if ($cx -eq '') { $cx = '0' }
            $cy = $el.GetAttribute('cy'); if ($cy -eq '') { $cy = '0' }
            $rx = $el.GetAttribute('rx'); if ($rx -eq '') { throw "<ellipse> without rx" }
            $ry = $el.GetAttribute('ry'); if ($ry -eq '') { throw "<ellipse> without ry" }
            "SvgEllipseElement(id = $idK, cx = $(F $cx), cy = $(F $cy), rx = $(F $rx), ry = $(F $ry), style = $style)"
        }
        'rect' {
            $rx = $el.GetAttribute('x'); if ($rx -eq '') { $rx = '0' }
            $ry = $el.GetAttribute('y'); if ($ry -eq '') { $ry = '0' }
            $w = $el.GetAttribute('width'); if ($w -eq '') { throw "<rect> without width" }
            $h = $el.GetAttribute('height'); if ($h -eq '') { throw "<rect> without height" }
            $rrx = $el.GetAttribute('rx'); $rry = $el.GetAttribute('ry')
            if ($rrx -eq '' -and $rry -eq '') { $rrx = '0'; $rry = '0' }
            elseif ($rrx -eq '') { $rrx = $rry }
            elseif ($rry -eq '') { $rry = $rrx }
            "SvgRectElement(id = $idK, x = $(F $rx), y = $(F $ry), width = $(F $w), height = $(F $h), rx = $(F $rrx), ry = $(F $rry), style = $style)"
        }
        default { throw "Unsupported element <$($el.Name)>" }
    }
}

function Emit-Group($idK, $elements) {
    $inner = ($elements | ForEach-Object { "        $(Emit-Element $_)" }) -join ",`n"
    "    SvgGroup(id = $idK, elements = listOf(`n$inner`n    ))"
}

$groups = @()
$topLevel = @()
foreach ($child in $svgEl.ChildNodes) {
    if ($child.NodeType -ne 'Element') { continue }
    if ($child.Name -eq 'g') { continue }
    if ($supportedElements -notcontains $child.Name) { throw "Unsupported top-level element <$($child.Name)>" }
    $topLevel += , $child
}
if ($topLevel.Count -gt 0) { $groups += , (Emit-Group 'null' $topLevel) }

foreach ($g in $svgEl.ChildNodes) {
    if ($g.NodeType -ne 'Element' -or $g.Name -ne 'g') { continue }
    Check-Attrs $g
    $id = $g.GetAttribute('id'); $idK = if ($id -eq '') { 'null' } else { '"' + (Esc-K $id) + '"' }
    $els = @()
    foreach ($c in $g.ChildNodes) {
        if ($c.NodeType -ne 'Element') { continue }
        if ($supportedElements -notcontains $c.Name) { throw "Unsupported element <$($c.Name)> in group '$id'" }
        $els += , $c
    }
    $groups += , (Emit-Group $idK $els)
}

$groupsKt = ($groups -join ",`n")

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("// GENERATED FILE - DO NOT EDIT BY HAND.")
[void]$sb.AppendLine("// Source: $Svg (original SVG kept as editable source; viewBox preserved).")
[void]$sb.AppendLine("// Regenerate: pwsh tools/svg_to_kotlin.ps1 -Svg <source.svg> -Out <this file> -Name $Name")
[void]$sb.AppendLine("// Conversion is lossless for the supported subset; anything unsupported makes the script fail.")
[void]$sb.AppendLine("package $Package")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgCircleElement")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgEllipseElement")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgFillRule")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgGroup")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgPaintStyle")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgRectElement")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgPathElement")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgStrokeCap")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgStrokeJoin")
[void]$sb.AppendLine("import com.gust4av033.appcopilotomoto.SvgVector")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("internal val $Name = SvgVector(")
[void]$sb.AppendLine("    viewBoxMinX = $(F $vbMinX),")
[void]$sb.AppendLine("    viewBoxMinY = $(F $vbMinY),")
[void]$sb.AppendLine("    viewBoxWidth = $(F $vbW),")
[void]$sb.AppendLine("    viewBoxHeight = $(F $vbH),")
[void]$sb.AppendLine("    groups = listOf(")
[void]$sb.AppendLine($groupsKt)
[void]$sb.AppendLine("    )")
[void]$sb.AppendLine(")")

$outDir = Split-Path -Parent $Out
if ($outDir) { New-Item -ItemType Directory -Force -Path $outDir | Out-Null }
[System.IO.File]::WriteAllText($Out, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote $Out"
