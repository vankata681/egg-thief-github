# Builds egg-thief-1.2.0.jar using only files the Minecraft launcher already installed:
# its bundled Java, the 26.2 game jar, Fabric Loader 0.19.3 and Fabric API from the mods folder.
$ErrorActionPreference = 'Stop'
$mc = "$env:APPDATA\.minecraft"
$build = "$PSScriptRoot\build"
$jar = "$build\egg-thief-1.2.0.jar"

$roots = "$env:LOCALAPPDATA\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime", "$mc\runtime"
$jdk = $roots | ForEach-Object { "$_\java-runtime-epsilon\windows-x64\java-runtime-epsilon\bin" } |
    Where-Object { Test-Path "$_\javac.exe" } | Select-Object -First 1
if (-not $jdk) { throw 'Java 25 not found. Start Minecraft 26.2 once from the launcher, then try again.' }
$api = Get-ChildItem "$mc\mods\fabric-api-*+26.2.jar" | Select-Object -Last 1
if (-not $api) { throw 'Fabric API for 26.2 is not in the mods folder.' }

if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory "$build\classes", "$build\api" | Out-Null

# Fabric API is a jar of jars; unpack the inner ones so javac can see them.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($api.FullName)
try {
    $zip.Entries | Where-Object FullName -like 'META-INF/jars/*.jar' | ForEach-Object {
        [IO.Compression.ZipFileExtensions]::ExtractToFile($_, "$build\api\$($_.Name)")
    }
} finally { $zip.Dispose() }

$cp = @("$mc\versions\26.2\26.2.jar", "$mc\libraries\net\fabricmc\fabric-loader\0.19.3\fabric-loader-0.19.3.jar")
$cp += (Get-ChildItem "$build\api\*.jar").FullName
$cp += (Get-ChildItem "$mc\libraries\net\fabricmc\sponge-mixin" -Recurse -Filter *.jar | Select-Object -Last 1).FullName
$gameJson = Get-Content "$mc\versions\26.2\26.2.json" -Raw | ConvertFrom-Json
$cp += $gameJson.libraries | ForEach-Object { "$mc\libraries\" + $_.downloads.artifact.path } | Where-Object { Test-Path $_ -PathType Leaf }

# The classpath is too long for a command line, so pass it in a file.
$quote = { '"' + ($args[0] -replace '\\', '/') + '"' }
$lines = @('-proc:none', '-Xlint:-deprecation', '--release 25', '-encoding UTF-8', "-d $(& $quote "$build\classes")", "-cp $(& $quote ($cp -join ';'))")
$lines += Get-ChildItem "$PSScriptRoot\src\java" -Recurse -Filter *.java | ForEach-Object { & $quote $_.FullName }
[IO.File]::WriteAllLines("$build\javac.args", $lines)

& "$jdk\javac.exe" -J-Xmx384m "@$build\javac.args"
if ($LASTEXITCODE) { throw 'Compile failed.' }
& "$jdk\jar.exe" --create --file $jar -C "$build\classes" . -C "$PSScriptRoot\src\resources" .
if ($LASTEXITCODE) { throw 'Packaging failed.' }
Write-Host "Built $jar"
