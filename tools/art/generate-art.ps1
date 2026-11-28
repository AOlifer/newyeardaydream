# Генерирует графические ресурсы приложения:
#   - баннер для главного экрана Android TV (320 x 180, xhdpi);
#   - квадратные значки для Android старше 8 (адаптивную иконку для 8+ описывают
#     векторные файлы рядом, её рисовать не нужно).
#
# Рисунок повторает сцену: ёлка со звездой и гирляндами, снеговик, шрифт Nunito.
# Используется System.Drawing (GDI+), поэтому скрипт работает только на Windows:
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\art\generate-art.ps1
#
# После правки запустите скрипт заново — файлы в app/src/main/res перезаписываются.

param(
    [string]$ProjectRoot = (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$Res = Join-Path $ProjectRoot 'app\src\main\res'
$FontFile = Join-Path $ProjectRoot 'app\src\main\assets\fonts\Nunito-VariableFont_wght.ttf'

# ----------------------------------------------------------------------------------------------
# Помощники
# ----------------------------------------------------------------------------------------------

function Get-Color([string]$Hex, [int]$Alpha = 255) {
    [System.Drawing.Color]::FromArgb(
        $Alpha,
        [Convert]::ToInt32($Hex.Substring(1, 2), 16),
        [Convert]::ToInt32($Hex.Substring(3, 2), 16),
        [Convert]::ToInt32($Hex.Substring(5, 2), 16))
}

function New-Canvas([int]$Width, [int]$Height) {
    $bitmap = [System.Drawing.Bitmap]::new($Width, $Height)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
    [pscustomobject]@{ Bitmap = $bitmap; Graphics = $graphics }
}

function Close-Canvas($Canvas) {
    $Canvas.Graphics.Dispose()
    $Canvas.Bitmap.Dispose()
}

# Рисуем в несколько раз крупнее и уменьшаем с качественной интерполяцией — так края получаются гладкими.
function Save-Resized($Canvas, [int]$Width, [int]$Height, [string]$Path) {
    $directory = Split-Path -Parent $Path
    if (-not (Test-Path $directory)) { New-Item -ItemType Directory -Path $directory | Out-Null }

    $target = [System.Drawing.Bitmap]::new($Width, $Height)
    $graphics = [System.Drawing.Graphics]::FromImage($target)
    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $graphics.DrawImage($Canvas.Bitmap, 0, 0, $Width, $Height)
    $graphics.Dispose()

    $target.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $target.Dispose()
    Close-Canvas $Canvas
    Write-Host "  $Path"
}

function New-RoundedRectPath([single]$X, [single]$Y, [single]$Width, [single]$Height, [single]$Radius) {
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    $d = $Radius * 2
    $path.AddArc($X, $Y, $d, $d, 180, 90)
    $path.AddArc($X + $Width - $d, $Y, $d, $d, 270, 90)
    $path.AddArc($X + $Width - $d, $Y + $Height - $d, $d, $d, 0, 90)
    $path.AddArc($X, $Y + $Height - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    $path
}

function New-DisplayFont([single]$SizePixels) {
    # Nunito — переменный шрифт: GDI+ берёт его обычное начертание, жирность добавляет сам.
    try {
        $collection = [System.Drawing.Text.PrivateFontCollection]::new()
        $collection.AddFontFile($FontFile)
        $family = $collection.Families[0]
        [System.Drawing.Font]::new($family, $SizePixels, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
    } catch {
        Write-Warning "Не удалось загрузить шрифт Nunito из $FontFile — используется системный шрифт."
        [System.Drawing.Font]::new('Segoe UI', $SizePixels, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
    }
}

# ----------------------------------------------------------------------------------------------
# Фигуры сцены. Геометрия та же, что в Kotlin-классах Tree и Snowman:
# смещения заданы от точки, где фигура стоит на земле, и умножаются на масштаб.
# ----------------------------------------------------------------------------------------------

function Draw-Star($Graphics, [single]$CenterX, [single]$CenterY, [single]$Outer, [single]$Inner, [string]$Color) {
    $points = [System.Drawing.PointF[]]::new(10)
    for ($i = 0; $i -lt 10; $i++) {
        $radius = if ($i % 2 -eq 0) { $Outer } else { $Inner }
        $angle = -[math]::PI / 2 + $i * [math]::PI / 5
        $points[$i] = [System.Drawing.PointF]::new(
            [single]($CenterX + [math]::Cos($angle) * $radius),
            [single]($CenterY + [math]::Sin($angle) * $radius))
    }
    $brush = [System.Drawing.SolidBrush]::new((Get-Color $Color))
    $Graphics.FillPolygon($brush, $points)
}

function Draw-Tree($Graphics, [single]$CenterX, [single]$GroundY, [single]$Scale) {
    $bulbColors = @('#FFD166', '#3DDC97', '#FF5E5B', '#4CC9F0', '#B388EB')
    $tiers = @(
        @{ Half = 175; Base = -60; Apex = -255; Color = '#1B7A4B' },
        @{ Half = 140; Base = -135; Apex = -305; Color = '#22915A' },
        @{ Half = 105; Base = -205; Apex = -400; Color = '#2AA868' }
    )

    $trunk = [System.Drawing.SolidBrush]::new((Get-Color '#6B4423'))
    $Graphics.FillRectangle($trunk, $CenterX - 22 * $Scale, $GroundY - 70 * $Scale, 44 * $Scale, 72 * $Scale)

    $bulbIndex = 0
    $bulbRadius = [math]::Max(1.2, 8.5 * $Scale)
    foreach ($tier in $tiers) {
        $apexY = $GroundY + $tier.Apex * $Scale
        $baseY = $GroundY + $tier.Base * $Scale
        $half = $tier.Half * $Scale
        $points = [System.Drawing.PointF[]]@(
            [System.Drawing.PointF]::new($CenterX, $apexY),
            [System.Drawing.PointF]::new(($CenterX - $half), $baseY),
            [System.Drawing.PointF]::new(($CenterX + $half), $baseY)
        )
        $brush = [System.Drawing.SolidBrush]::new((Get-Color $tier.Color))
        $Graphics.FillPolygon($brush, $points)

        # Гирлянда провисает вдоль нижнего края яруса.
        $bulbs = [int][math]::Round($tier.Half / 40)
        for ($i = 0; $i -lt $bulbs; $i++) {
            $share = ($i + 0.5) / $bulbs - 0.5
            $x = $CenterX + $share * 1.6 * $half
            $y = $baseY - 0.25 * ($baseY - $apexY) + [math]::Sin(($i + 0.5) / $bulbs * [math]::PI) * 0.15 * (2 * $half)
            $color = $bulbColors[$bulbIndex % $bulbColors.Count]
            $glow = [System.Drawing.SolidBrush]::new((Get-Color $color 80))
            $Graphics.FillEllipse($glow, $x - 2.4 * $bulbRadius, $y - 2.4 * $bulbRadius, 4.8 * $bulbRadius, 4.8 * $bulbRadius)
            $bulb = [System.Drawing.SolidBrush]::new((Get-Color $color))
            $Graphics.FillEllipse($bulb, $x - $bulbRadius, $y - $bulbRadius, 2 * $bulbRadius, 2 * $bulbRadius)
            $bulbIndex++
        }
    }

    Draw-Star $Graphics $CenterX ($GroundY - 415 * $Scale) (28 * $Scale) (12 * $Scale) '#FFD84D'
}

function Draw-Snowman($Graphics, [single]$CenterX, [single]$GroundY, [single]$Scale) {
    $snow = [System.Drawing.SolidBrush]::new((Get-Color '#FFFFFF'))
    $outline = [System.Drawing.Pen]::new((Get-Color '#9FBFE8'), [single][math]::Max(1.0, 3.5 * $Scale))
    $coal = [System.Drawing.SolidBrush]::new((Get-Color '#1B2A41'))
    $hat = [System.Drawing.SolidBrush]::new((Get-Color '#E63946'))
    $carrot = [System.Drawing.SolidBrush]::new((Get-Color '#FF8C42'))
    $stick = [System.Drawing.Pen]::new((Get-Color '#6B4423'), [single][math]::Max(1.0, 7 * $Scale))

    $balls = @(@{ Y = -93; R = 93 }, @{ Y = -225; R = 70 }, @{ Y = -327; R = 50 })
    foreach ($ball in $balls) {
        $y = $GroundY + $ball.Y * $Scale
        $r = $ball.R * $Scale
        $Graphics.FillEllipse($snow, $CenterX - $r, $y - $r, 2 * $r, 2 * $r)
        $Graphics.DrawEllipse($outline, $CenterX - $r, $y - $r, 2 * $r, 2 * $r)
    }

    $Graphics.DrawLine($stick, $CenterX - 52 * $Scale, $GroundY - 238 * $Scale, $CenterX - 128 * $Scale, $GroundY - 285 * $Scale)
    $Graphics.DrawLine($stick, $CenterX + 52 * $Scale, $GroundY - 238 * $Scale, $CenterX + 130 * $Scale, $GroundY - 285 * $Scale)

    $eye = 5.5 * $Scale
    foreach ($sign in @(-1, 1)) {
        $x = $CenterX + $sign * 18 * $Scale
        $Graphics.FillEllipse($coal, $x - $eye, $GroundY - 338 * $Scale - $eye, 2 * $eye, 2 * $eye)
    }
    foreach ($buttonY in @(-252, -224, -196)) {
        $Graphics.FillEllipse($coal, $CenterX - 5 * $Scale, $GroundY + $buttonY * $Scale - 5 * $Scale, 10 * $Scale, 10 * $Scale)
    }

    $nose = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new(($CenterX + 4 * $Scale), ($GroundY - 322 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX + 52 * $Scale), ($GroundY - 314 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX + 4 * $Scale), ($GroundY - 306 * $Scale))
    )
    $Graphics.FillPolygon($carrot, $nose)

    # Воротник шарфа и шапка с опушкой и помпоном.
    $Graphics.FillRectangle($hat, $CenterX - 64 * $Scale, $GroundY - 304 * $Scale, 128 * $Scale, 24 * $Scale)
    $cap = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new(($CenterX - 50 * $Scale), ($GroundY - 362 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX - 46 * $Scale), ($GroundY - 415 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX + 4 * $Scale), ($GroundY - 443 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX + 46 * $Scale), ($GroundY - 432 * $Scale)),
        [System.Drawing.PointF]::new(($CenterX + 50 * $Scale), ($GroundY - 362 * $Scale))
    )
    $Graphics.FillPolygon($hat, $cap)
    $Graphics.FillEllipse($snow, $CenterX + 35 * $Scale, $GroundY - 443 * $Scale, 22 * $Scale, 22 * $Scale)
    $brim = New-RoundedRectPath ($CenterX - 56 * $Scale) ($GroundY - 372 * $Scale) (112 * $Scale) (20 * $Scale) (10 * $Scale)
    $Graphics.FillPath($snow, $brim)
}

# ----------------------------------------------------------------------------------------------
# Фон: ночное небо, звёзды, луна и два заснеженных холма. Все координаты — доли ширины и высоты.
# ----------------------------------------------------------------------------------------------

function Draw-Backdrop($Graphics, [single]$Width, [single]$Height, [int]$Seed, [bool]$WithMoon) {
    $rect = [System.Drawing.RectangleF]::new(0, 0, $Width, $Height)
    $sky = [System.Drawing.Drawing2D.LinearGradientBrush]::new($rect, (Get-Color '#0A1440'), (Get-Color '#5A4BB5'), [single]90)
    $Graphics.FillRectangle($sky, $rect)

    $random = [System.Random]::new($Seed)
    $starCount = [int]($Width * $Height / 700)
    for ($i = 0; $i -lt $starCount; $i++) {
        $x = $random.NextDouble() * $Width
        $y = $random.NextDouble() * $Height * 0.62
        $alpha = $random.Next(90, 230)
        $star = [System.Drawing.SolidBrush]::new((Get-Color '#FFFFFF' $alpha))
        $Graphics.FillEllipse($star, [single]$x, [single]$y, [single]1.3, [single]1.3)
    }

    if ($WithMoon) {
        $moonX = $Width * 0.35
        $moonY = $Height * 0.17
        $moonR = $Height * 0.067
        # Ореол — много слабых колец: по отдельности каждое едва заметно, вместе дают плавное свечение.
        foreach ($step in 6..1) {
            $halo = 1.0 + 0.38 * $step
            $glow = [System.Drawing.SolidBrush]::new((Get-Color '#FFF3B0' 22))
            $Graphics.FillEllipse($glow, [single]($moonX - $moonR * $halo), [single]($moonY - $moonR * $halo), [single](2 * $moonR * $halo), [single](2 * $moonR * $halo))
        }
        $moon = [System.Drawing.SolidBrush]::new((Get-Color '#FFF3B0'))
        $Graphics.FillEllipse($moon, [single]($moonX - $moonR), [single]($moonY - $moonR), [single](2 * $moonR), [single](2 * $moonR))
    }

    $far = [System.Drawing.SolidBrush]::new((Get-Color '#8FA9DC'))
    $Graphics.FillEllipse($far, -0.28 * $Width, 0.81 * $Height, 1.56 * $Width, 0.5 * $Height)
    $near = [System.Drawing.SolidBrush]::new((Get-Color '#E3EEFF'))
    $Graphics.FillEllipse($near, -0.25 * $Width, 0.90 * $Height, 1.5 * $Width, 0.44 * $Height)
}

# ----------------------------------------------------------------------------------------------
# Баннер Android TV
# ----------------------------------------------------------------------------------------------

function New-Banner {
    $supersample = 4
    $canvas = New-Canvas (320 * $supersample) (180 * $supersample)
    $g = $canvas.Graphics
    $g.ScaleTransform($supersample, $supersample)

    Draw-Backdrop $g 320 180 7 $true
    Draw-Tree $g 50 176 0.26
    Draw-Snowman $g 290 176 0.17

    $random = [System.Random]::new(11)
    $snow = [System.Drawing.SolidBrush]::new((Get-Color '#FFFFFF' 220))
    for ($i = 0; $i -lt 45; $i++) {
        $x = $random.NextDouble() * 320
        $y = $random.NextDouble() * 180
        $d = 1.2 + $random.NextDouble() * 1.8
        $g.FillEllipse($snow, [single]$x, [single]$y, [single]$d, [single]$d)
    }

    # Текст рисуется без масштабирования мира: координаты и кегль умножаются на коэффициент вручную.
    $g.ResetTransform()
    $format = [System.Drawing.StringFormat]::new()
    $format.Alignment = [System.Drawing.StringAlignment]::Center
    $format.LineAlignment = [System.Drawing.StringAlignment]::Center
    $font = New-DisplayFont (33 * $supersample)
    $shadow = [System.Drawing.SolidBrush]::new((Get-Color '#0A1440' 150))
    $white = [System.Drawing.SolidBrush]::new((Get-Color '#FFFFFF'))
    foreach ($line in @(@{ Text = 'New Year'; Y = 76 }, @{ Text = 'Dream'; Y = 118 })) {
        $g.DrawString($line.Text, $font, $shadow, [single](205 * $supersample), [single](($line.Y + 2) * $supersample), $format)
        $g.DrawString($line.Text, $font, $white, [single](205 * $supersample), [single]($line.Y * $supersample), $format)
    }
    $font.Dispose()
    $format.Dispose()

    Save-Resized $canvas 320 180 (Join-Path $Res 'drawable-xhdpi\tv_banner.png')
}

# ----------------------------------------------------------------------------------------------
# Квадратные значки (для Android младше 8; начиная с 8 система собирает адаптивную иконку
# из векторных слоёв). Рисунок тот же, что у переднего плана адаптивной иконки:
# ёлка в центре квадратного «окна» со снежным холмом внизу.
# ----------------------------------------------------------------------------------------------

function New-Icon([int]$Size) {
    $supersample = if ($Size -le 96) { 8 } else { 4 }
    $canvas = New-Canvas ($Size * $supersample) ($Size * $supersample)
    $g = $canvas.Graphics
    $g.ScaleTransform($supersample, $supersample)
    $g.Clear([System.Drawing.Color]::Transparent)

    $margin = $Size * 0.02
    $side = $Size - 2 * $margin
    $tile = New-RoundedRectPath $margin $margin $side $side ($Size * 0.2)
    $g.SetClip($tile)

    # Квадрат 108 x 108 условных единиц — как у адаптивной иконки.
    $unit = $Size / 108.0
    Draw-Backdrop $g $Size $Size 5 $false
    $mound = [System.Drawing.SolidBrush]::new((Get-Color '#E3EEFF'))
    $g.FillEllipse($mound, -0.1 * $Size, 0.76 * $Size, 1.2 * $Size, 0.4 * $Size)
    Draw-Tree $g (54 * $unit) (86 * $unit) (0.14 * $unit)

    $g.ResetClip()
    $density = $IconDensities[$Size]
    Save-Resized $canvas $Size $Size (Join-Path $Res "mipmap-$density\ic_launcher.png")
}

# Размеры значков в пикселях и соответствующие им папки плотностей экрана.
$IconDensities = @{ 48 = 'mdpi'; 72 = 'hdpi'; 96 = 'xhdpi'; 144 = 'xxhdpi'; 192 = 'xxxhdpi' }

Write-Host 'Баннер и значки:'
New-Banner
foreach ($size in @(48, 72, 96, 144, 192)) {
    New-Icon $size
}
