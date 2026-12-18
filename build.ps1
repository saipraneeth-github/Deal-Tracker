$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
New-Item -ItemType Directory -Force build | Out-Null
$localJdk=Get-ChildItem build -Directory -Filter 'jdk*' | Select-Object -First 1
if($localJdk){$env:JAVA_HOME=$localJdk.FullName}
if(!$env:JAVA_HOME){throw 'Set JAVA_HOME to a JDK 17 installation'}
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$bt="build\android-15"
$android="build\android-35\android.jar"
if(!(Test-Path $android) -and $env:ANDROID_HOME){
 $bt=Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
 $android=Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'
}
if(!(Test-Path $android) -or !(Test-Path "$bt/aapt.exe")){throw 'Install Android platform 35 and build-tools 35.0.0'}
function Check-BuildResult {if($LASTEXITCODE -ne 0){throw 'Build failed'}}
New-Item -ItemType Directory -Force build/classes | Out-Null
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$bt/core-lambda-stubs.jar;$android" -d build/classes (Get-ChildItem src/*.java).FullName
Check-BuildResult
New-Item -ItemType Directory -Force build/tests | Out-Null
javac -encoding UTF-8 -cp build/classes -d build/tests (Get-ChildItem tests/*.java).FullName
Check-BuildResult
java -cp "build/classes;build/tests" local.dealwatch.RulesTest
Check-BuildResult
java -cp "build/classes;build/tests" local.dealwatch.RankerTest
Check-BuildResult
jar cf build/app.jar -C build/classes .
Check-BuildResult
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 28 --lib $android --output build build/app.jar
Check-BuildResult
& "$bt\aapt.exe" package -f -S res -M AndroidManifest.xml -I $android -F build/base.apk
Check-BuildResult
jar uf build/base.apk -C build classes.dex
Check-BuildResult
& "$bt\zipalign.exe" -f 4 build/base.apk build/aligned.apk
Check-BuildResult
if(!(Test-Path build/local.jks)){
 $env:DEAL_SIGN=[guid]::NewGuid().ToString()
 ConvertFrom-SecureString (ConvertTo-SecureString $env:DEAL_SIGN -AsPlainText -Force) | Set-Content build/key.dpapi
 keytool -genkeypair -keystore build/local.jks -storepass:env DEAL_SIGN -alias deal -keyalg RSA -validity 9000 -dname 'CN=Local Deal Watch'
 Check-BuildResult
}else{$env:DEAL_SIGN=[Net.NetworkCredential]::new('',(Get-Content build/key.dpapi | ConvertTo-SecureString)).Password}
java -jar "$bt/lib/apksigner.jar" sign --ks build/local.jks --ks-pass env:DEAL_SIGN --out DealWatch.apk build/aligned.apk
Check-BuildResult
Remove-Item Env:DEAL_SIGN
java -jar "$bt/lib/apksigner.jar" verify DealWatch.apk
Check-BuildResult
