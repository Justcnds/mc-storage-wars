$ErrorActionPreference = "Stop"

$ProjectDir = $PSScriptRoot
$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
$Javac = Join-Path $JdkBin "javac.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$McRoot = "D:\mc\PCL全版本\.minecraft"
$McInstance = Join-Path $McRoot "versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器"
$McIntermediary = Join-Path $McInstance ".fabric\remappedJars\minecraft-1.20.4-0.17.2\client-intermediary.jar"
$ProcessedMods = Join-Path $McInstance ".fabric\processedMods"
$ModsDir = Join-Path $McInstance "mods"
$LibRoot = Join-Path $McRoot "libraries"

$FabricApiJars = Get-ChildItem -Path $ProcessedMods -Filter "fabric-*.jar" | Select-Object -ExpandProperty FullName

$CompileJars = @(
    $McIntermediary,
    (Join-Path $LibRoot "net\fabricmc\fabric-loader\0.17.2\fabric-loader-0.17.2.jar"),
    (Join-Path $LibRoot "org\joml\joml\1.10.5\joml-1.10.5.jar"),
    (Join-Path $LibRoot "com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"),
    (Join-Path $LibRoot "org\slf4j\slf4j-api\2.0.7\slf4j-api-2.0.7.jar"),
    (Join-Path $LibRoot "com\google\guava\guava\32.1.2-jre\guava-32.1.2-jre.jar"),
    (Join-Path $LibRoot "com\mojang\brigadier\1.2.9\brigadier-1.2.9.jar"),
    (Join-Path $LibRoot "com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar"),
    (Join-Path $LibRoot "it\unimi\dsi\fastutil\8.5.12\fastutil-8.5.12.jar"),
    (Join-Path $LibRoot "org\lwjgl\lwjgl-glfw\3.3.2\lwjgl-glfw-3.3.2.jar"),
    (Join-Path $LibRoot "io\netty\netty-buffer\4.1.97.Final\netty-buffer-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-common\4.1.97.Final\netty-common-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-transport\4.1.97.Final\netty-transport-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-codec\4.1.97.Final\netty-codec-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-handler\4.1.97.Final\netty-handler-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-resolver\4.1.97.Final\netty-resolver-4.1.97.Final.jar")
) + $FabricApiJars

foreach ($j in $CompileJars) {
    if (-not (Test-Path -LiteralPath $j)) {
        throw "Missing compile dependency JAR: $j"
    }
}

$BuildDir = Join-Path $ProjectDir "build"
$ClassesDir = Join-Path $BuildDir "classes"
$LibsOut = Join-Path $BuildDir "libs"

if (Test-Path -LiteralPath $ClassesDir) { Remove-Item -LiteralPath $ClassesDir -Recurse -Force }
New-Item -ItemType Directory -Path $ClassesDir -Force | Out-Null
New-Item -ItemType Directory -Path $LibsOut -Force | Out-Null

$Classpath = $CompileJars -join ";"
$Sources = Get-ChildItem -Path (Join-Path $ProjectDir "src\main\java") -Recurse -Filter "*.java" |
    Select-Object -ExpandProperty FullName

Write-Host "[mc-storage-wars] Compiling $($Sources.Count) Java files..."
& $Javac --release 17 -encoding UTF-8 -proc:none -Xlint:unchecked -cp $Classpath -d $ClassesDir $Sources
if ($LASTEXITCODE -ne 0) {
    throw "Compilation failed with exit code $LASTEXITCODE"
}

Write-Host "[mc-storage-wars] Copying resources..."
$ResDir = Join-Path $ProjectDir "src\main\resources"
Copy-Item -Path (Join-Path $ResDir "*") -Destination $ClassesDir -Recurse -Force

$OutJar = Join-Path $LibsOut "mc-storage-wars-1.0.0.jar"
$Manifest = Join-Path $ResDir "META-INF\MANIFEST.MF"
& $JarTool cfm $OutJar $Manifest -C $ClassesDir .
if ($LASTEXITCODE -ne 0) {
    throw "JAR packaging failed"
}

$InstalledJar = Join-Path $ModsDir "mc-storage-wars-1.0.0.jar"
try {
    Copy-Item -LiteralPath $OutJar -Destination $InstalledJar -Force
    Write-Host "[mc-storage-wars] Installed mod JAR to: $InstalledJar"
} catch {
    Write-Warning "[mc-storage-wars] Could not overwrite $InstalledJar (Minecraft may be running). Built JAR at $OutJar"
}
