# Compila o APK do T1 sem Gradle, so com as ferramentas do SDK e do NDK.
# Uso: powershell -ExecutionPolicy Bypass -File build.ps1
# Saida: build\sb3-latencia.apk
$ErrorActionPreference = 'Stop'
$sdk  = 'C:\Android\Sdk'
$bt   = "$sdk\build-tools\36.0.0"
$jar  = "$sdk\platforms\android-37.0\android.jar"
$ndk  = "$sdk\ndk\30.0.16248370\toolchains\llvm\prebuilt\windows-x86_64\bin"
$p    = $PSScriptRoot
$out  = "$p\build"

function Step($name, [scriptblock]$cmd) {
    Write-Output "=== $name"
    & $cmd 2>&1 | ForEach-Object { "$_" }
    if ($LASTEXITCODE -ne 0) { throw "$name falhou (codigo $LASTEXITCODE)" }
}

if (Test-Path $out) { Get-ChildItem $out -Exclude 'debug.keystore' | Remove-Item -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$out\classes", "$out\dex", "$out\lib\arm64-v8a" | Out-Null

Step 'clang (libt1.so)' { & "$ndk\clang.exe" --target=aarch64-linux-android36 -O2 -Wall -fPIC -shared -o "$out\lib\arm64-v8a\libt1.so" "$p\jni\t1.c" -laaudio -llog -lm }
Step 'aapt2 link' { & "$bt\aapt2.exe" link -o "$out\base.apk" -I $jar --manifest "$p\AndroidManifest.xml" --min-sdk-version 36 --target-sdk-version 37 }
Step 'javac' { & javac -source 11 -target 11 -Xlint:-options -cp $jar -d "$out\classes" "$p\src\dev\gattiboni\sb3lat\MainActivity.java" }
$classes = Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
Step 'd8' { & "$bt\d8.bat" --lib $jar --min-api 36 --output "$out\dex" $classes }

Copy-Item "$out\base.apk" "$out\unaligned.apk" -Force
Push-Location "$out\dex"
Step 'aapt add dex' { & "$bt\aapt.exe" add "$out\unaligned.apk" classes.dex }
Pop-Location
Push-Location $out
Step 'aapt add lib' { & "$bt\aapt.exe" add "$out\unaligned.apk" lib/arm64-v8a/libt1.so }
Pop-Location
Step 'zipalign' { & "$bt\zipalign.exe" -f -p 4 "$out\unaligned.apk" "$out\aligned.apk" }

$ks = "$out\debug.keystore"
if (-not (Test-Path $ks)) {
    Write-Output '=== keytool'
    $ErrorActionPreference = 'Continue'
    & keytool -genkeypair -keystore $ks -storepass android -keypass android -alias spike -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=mobile_DJ spike' 2>&1 | Out-Null
    $ErrorActionPreference = 'Stop'
    if (-not (Test-Path $ks)) { throw 'keytool falhou' }
}
Step 'apksigner' { & "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android --out "$out\sb3-latencia.apk" "$out\aligned.apk" }
Write-Output "OK: $out\sb3-latencia.apk ($((Get-Item "$out\sb3-latencia.apk").Length) bytes)"
