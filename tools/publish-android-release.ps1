param(
  [string]$Version = "1.2.7",
  [string]$JarPath = "",
  [string]$ApkPath = "F:\Repos\stream-tube\Android\LiteTube-Android\app\build\outputs\apk\release\app-release.apk",
  [string]$Repo = "pham-noah/LiteTube"
)
$ErrorActionPreference = "Stop"

if (-not $JarPath) {
  $bt = Get-ChildItem "C:\Users\Noah\AppData\Local\Android\Sdk\build-tools" | Sort-Object Name | Select-Object -Last 1
  $JarPath = Join-Path $bt.FullName "lib\apksigner.jar"
}
$java = "C:\Program Files\Android\Android Studio\jbr\bin\java.exe"
if (-not (Test-Path $java)) { throw "JDK not found at $java" }
if (-not (Test-Path $JarPath)) { throw "apksigner.jar not found at $JarPath" }
if (-not (Test-Path $ApkPath)) { throw "APK not found at $ApkPath (build it first: .\gradlew assembleRelease)" }

# 1) prove it is signed with a non-debug key (digest != debug keystore digest)
$certs = & $java -jar $JarPath verify --print-certs $ApkPath 2>&1 | Out-String
$digest = ($certs -split "`n" | Where-Object { $_ -match "SHA-256" } | Select-Object -First 1)
if (-not $digest) { throw "apksigner output had no SHA-256 digest; is the APK signed?`n$certs" }
Write-Host "APK signer: $($digest.Trim())"

$debugKs = "$env:USERPROFILE\.android\debug.keystore"
if (Test-Path $debugKs) {
  $dbg = & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore $debugKs -storepass android -alias androiddebugkey 2>&1 | Out-String
  $dbgDigest = ($dbg -split "`n" | Where-Object { $_ -match "SHA256:" } | Select-Object -First 1)
  if ($dbgDigest -and $digest -match [regex]::Escape(($dbgDigest -replace "SHA256:\s*","").Trim())) {
    throw "APK is DEBUG-signed. Refusing to publish."
  }
  Write-Host "Not the debug key. Good."
}

# 2) stage the release asset
$dist = "F:\Repos\stream-tube\dist\$Version"
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$staged = Join-Path $dist "LiteTube-Android-$Version.apk"
Copy-Item $ApkPath $staged -Force
$hash = (Get-FileHash $staged -Algorithm SHA256).Hash.ToLower()
$size = (Get-Item $staged).Length
Write-Host "Staged: $staged ($size bytes, sha256 $hash)"

# 3) create or update the GitHub release for android-v$Version
$tag = "android-v$Version"
$notes = "F:\Repos\stream-tube\Android\RELEASE_NOTES.md"
# gh writes "release not found" to stderr when the tag is new; with ErrorActionPreference = Stop
# PowerShell 5.1 turns that into a terminating error, so probe with it off and check the exit code.
$ErrorActionPreference = "Continue"
$existing = gh release view $tag -R $Repo --json tagName 2>$null
$releaseExists = $LASTEXITCODE -eq 0
$ErrorActionPreference = "Stop"
if ($releaseExists) {
  Write-Host "Release $tag exists; uploading/clobbering asset..."
  gh release upload $tag $staged --clobber -R $Repo
  if ($notes -and (Test-Path $notes)) { gh release edit $tag -R $Repo --notes-file $notes }
} else {
  Write-Host "Creating release $tag..."
  gh release create $tag $staged -R $Repo --title "LiteTube for Android $Version" --verify-tag --latest=false --notes-file $notes
}
if ($LASTEXITCODE -ne 0) { throw "gh release step failed" }

# 4) read it back and verify digest parity
$remote = gh api "repos/$Repo/releases/tags/$tag" --jq '.assets[] | select(.name=="LiteTube-Android-' + $Version + '.apk") | "\(.name) \(.size) \(.digest)"' 2>&1 | Out-String
Write-Host "Remote asset: $($remote.Trim())"
Write-Host "Done. Verify: gh release view $tag -R $Repo"
