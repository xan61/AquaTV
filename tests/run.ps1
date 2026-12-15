$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
$D = Join-Path ([System.IO.Path]::GetTempPath()) ([System.Guid]::NewGuid().ToString())
try {
    New-Item -ItemType Directory -Path $D | Out-Null
    $P = 'app/src/main/java/dev/aquatv/launcher'
    & javac -encoding UTF-8 --release 17 -d $D "$P/StreamUrl.java" "$P/LaunchPolicy.java" "$P/RecoveryTracker.java" "$P/LanServer.java" "$P/HttpCheck.java" tests/HttpTest.java 'tests/LogicTest.java'
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }
    & java -cp $D dev.aquatv.launcher.LogicTest
    if ($LASTEXITCODE -ne 0) { throw 'LogicTest failed' }
    & java -cp $D dev.aquatv.launcher.HttpTest
    if ($LASTEXITCODE -ne 0) { throw "HttpTest failed" }
} finally { Remove-Item -Recurse -Force $D -ErrorAction SilentlyContinue; Pop-Location }
