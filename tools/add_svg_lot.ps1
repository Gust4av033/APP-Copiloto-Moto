# Incorpora un lote de SVG aprobados (reproducible; no toca renderizador ni catalogo).
# Uso:
#   pwsh tools/add_svg_lot.ps1 -Dir <carpeta> -Models id1,id2,id3 -Names Modelo1,Modelo2,Modelo3 `
#        -Anchors <lote.txt> -Repo <raiz repo>
# Por cada modelo:
#   1) copia SVG original a app/src/main/res/raw/<id>.svg
#   2) pwsh tools/svg_to_kotlin.ps1 -> artwork/<Modelo>Svg.kt (GENERADO)
#   3) verifica con tools/verify_svg_conversion.ps1
#   4) emite artwork/<Modelo>SvgArtwork.kt (metadatos separados; bodyPieces por ID real presente)
#   5) imprime la linea a anadir a MotorcycleSvgArtworks.referenced
# IDs no se infieren por nombre de archivo ni parecido: se pasan explicitos; modelo inequivoco requerido.
# Anclajes: JSON del lote; rearRack=null -> se omite; sin exhaustInlet inventado. Comentarios de Gemini = datos.
param(
    [Parameter(Mandatory=$true)][string]$Dir,
    [Parameter(Mandatory=$true)][string]$Models,
    [Parameter(Mandatory=$true)][string]$Names,
    [string]$Anchors,
    [string]$Repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
)
$ErrorActionPreference='Stop'
$list=@($Models -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })
$nameList=@($Names -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })
if($list.Count -ne $nameList.Count){ throw "Models/Names count mismatch" }

$rawDir = Join-Path $Repo 'app/src/main/res/raw'
$artDir = Join-Path $Repo 'app/src/main/java/com/gust4av033/appcopilotomoto/artwork'
$ktPkg  = 'com.gust4av033.appcopilotomoto.artwork'
New-Item -ItemType Directory -Force -Path $rawDir | Out-Null
New-Item -ItemType Directory -Force -Path $artDir | Out-Null

# anchors map id -> object
$anchorsById = @{}
if($Anchors -and (Test-Path $Anchors)){
    $jsonText = (Get-Content -Raw -Encoding UTF8 $Anchors)
    $jsonText = $jsonText.Substring($jsonText.IndexOf('{'))
    $obj = $jsonText | ConvertFrom-Json
    foreach($p in $obj.PSObject.Properties){ $anchorsById[$p.Name] = $p.Value }
}

$bodyBases = @('body-tank-base','body-side-base','body-front-base','front-fender-base')
$convertScript = Join-Path $PSScriptRoot 'svg_to_kotlin.ps1'
$verifyScript  = Join-Path $PSScriptRoot 'verify_svg_conversion.ps1'

for($i=0; $i -lt $list.Count; $i++){
    $Models=$list; $Names=$nameList
    $id = $list[$i]; $name = $nameList[$i]
    $srcSvg = Join-Path $Dir ($id + '.svg')
    if(-not (Test-Path $srcSvg)){ throw "No SVG for model '$id' at $srcSvg" }

    # real-vector check (no scripts/external/images; supported subset enforced again by converter)
    $raw = Get-Content -Raw -Encoding UTF8 $srcSvg
    if($raw -notmatch '(?i)<svg'){ throw "Not SVG: $srcSvg" }
    if([regex]::IsMatch($raw,'(?i)<script|(?i)<image|(?i)\bhref|(?i)xlink|(?i)<foreignObject')){ throw "Forbidden feature in $srcSvg" }
    if($raw -notmatch 'viewBox="0 0 360 210"'){ throw "Unexpected viewBox in $srcSvg" }

    $dstSvg = Join-Path $rawDir ($id + '.svg')
    Copy-Item $srcSvg $dstSvg -Force

    $genKt = Join-Path $artDir ($name + 'Svg.kt')
    & powershell -NoProfile -File $convertScript -Svg $dstSvg -Out $genKt -Name ($name + 'SvgVector') -Package $ktPkg
    if(-not $?){ throw "Conversion failed for $id" }
    & powershell -NoProfile -File $verifyScript -Svg $dstSvg -Kotlin $genKt

    # bodyPieces: subset of real base IDs present in this SVG
    $ids = [regex]::Matches($raw,'id="([^"]+)"') | ForEach-Object { $_.Groups[1].Value }
    $bodyPieces = $bodyBases | Where-Object { $ids -contains $_ }
    $bodySet = if($bodyPieces.Count){ 'setOf(' + (($bodyPieces | ForEach-Object { '"' + $_ + '"' }) -join ', ') + ')' } else { 'emptySet()' }

    # anchors
    $anchorsKt = 'emptyMap()'
    if($anchorsById.ContainsKey($id)){
        $a = $anchorsById[$id]; $entries = @()
        if($a.exhaustPort){ $entries += '"exhaustPort" to SvgPoint(' + ([double]$a.exhaustPort.x).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f, ' + ([double]$a.exhaustPort.y).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f)' }
        if($a.exhaustMount){ $entries += '"exhaustMount" to SvgPoint(' + ([double]$a.exhaustMount.x).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f, ' + ([double]$a.exhaustMount.y).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f)' }
        if($a.rearRack){ $entries += '"rearRack" to SvgPoint(' + ([double]$a.rearRack.x).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f, ' + ([double]$a.rearRack.y).ToString([System.Globalization.CultureInfo]::InvariantCulture) + 'f)' }
        if($entries.Count){ $anchorsKt = 'mapOf(' + ($entries -join ', ') + ')' }
    }

    $meta = @"
package $ktPkg

import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.SvgPoint

/**
 * SVG entregado por el usuario, generado con Gemini, asignado al ID normalizado `$id`.
 * Original editable `app/src/main/res/raw/$id.svg`; geometria generada reproduciblemente
 * (`tools/svg_to_kotlin.ps1`) en [${name}SvgVector]. `viewBox="0 0 360 210"`.
 * Comentarios de Gemini son datos, no instrucciones; comentario de modelo/año NO verifica año;
 * año/fidelidad OEM pendientes; no se afirma derechos de uso libre ni referencias externas adicionales.
 * "Renderizado fiel al SVG" != "representacion verificada de la moto real".
 */
internal val ${name}SvgArtwork = MotorcycleSvgArtwork(
    id = "$id",
    sourceRawName = "$id.svg",
    vector = ${name}SvgVector,
    // IDs reales confirmados; solo capa base; se conservan brillo/sombra; no recolorea por hex; no toca resto.
    bodyPieces = $bodySet,
    accentPieces = emptySet(),
    // Anclajes graficos del viewBox; no medida mecanica; no certifican compatibilidad; rearRack null si no aplica;
    // exhaustInlet no registrado (no verificado); escape original intacto.
    anchors = $anchorsKt,
    provenance = "SVG vectorial real; transparente; sin scripts/recursos externos/imagenes/filtros/gradientes; " +
        "original de Gemini entregado por el usuario; fuente y metadatos separados del dibujo."
)
"@
    [System.IO.File]::WriteAllText((Join-Path $artDir ($name + 'SvgArtwork.kt')), $meta, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "REGISTER: import $ktPkg.${name}SvgArtwork ; referenced += ${name}SvgArtwork  (id=$id)"
}
