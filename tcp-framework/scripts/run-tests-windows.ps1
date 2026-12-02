$ErrorActionPreference = 'Stop'
$modulePath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$projectPath = (Resolve-Path -LiteralPath (Join-Path $modulePath '..')).Path
$fileSystem = New-Object -ComObject Scripting.FileSystemObject
$shortPath = $fileSystem.GetFolder($projectPath).ShortPath
if ($shortPath -match '[^\x00-\x7F]') {
    throw 'Cannot obtain an ASCII path. Check Windows short-name support.'
}
$buildPath = Join-Path $modulePath 'build'
New-Item -ItemType Directory -Force -Path $buildPath | Out-Null
$initScript = Join-Path $buildPath 'windows-test-classpath.gradle'
@'
allprojects {
    tasks.withType(Test).configureEach {
        doFirst {
            def rootPath = rootProject.projectDir.absolutePath
            def shortRoot = System.getenv('TCP_FRAMEWORK_SHORT_ROOT')
            classpath = files(classpath.files.collect {
                it.absolutePath.replace(rootPath, shortRoot)
            })
        }
    }
}
'@ | Set-Content -Encoding ascii -LiteralPath $initScript
$previousShortRoot = $env:TCP_FRAMEWORK_SHORT_ROOT
try {
    $env:TCP_FRAMEWORK_SHORT_ROOT = $shortPath
    & (Join-Path $projectPath 'gradlew.bat') ':tcp-framework:test' '--init-script' $initScript '--console=plain'
    $testExitCode = $LASTEXITCODE
} finally {
    $env:TCP_FRAMEWORK_SHORT_ROOT = $previousShortRoot
}
exit $testExitCode
