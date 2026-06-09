param(
    [string]$WebUrl = "http://localhost:3000",
    [string]$ApiUrl = "http://localhost:18080"
)

$ErrorActionPreference = "Stop"

function Wait-HttpOk {
    param(
        [string]$Url,
        [int]$TimeoutSeconds = 90
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
            if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 300) {
                return
            }
        } catch {
            Start-Sleep -Seconds 2
        }
    } while ((Get-Date) -lt $deadline)

    throw "Timed out waiting for $Url"
}

docker compose up --build -d

Wait-HttpOk "$ApiUrl/actuator/health"
Wait-HttpOk $WebUrl

$tempDir = Join-Path $env:TEMP "files-manager-smoke"
New-Item -ItemType Directory -Force -Path $tempDir | Out-Null
$sourceVideo = Join-Path $tempDir "source.mp4"
$resultVideo = Join-Path $tempDir "compressed.mp4"

docker compose exec -T api ffmpeg -y `
    -f lavfi -i testsrc=size=640x360:rate=24 `
    -f lavfi -i sine=frequency=880:sample_rate=44100 `
    -t 3 `
    -c:v libx264 -pix_fmt yuv420p `
    -c:a aac `
    /tmp/source.mp4 | Out-Null

docker compose cp api:/tmp/source.mp4 $sourceVideo | Out-Null

$createResponse = curl.exe -s `
    -F "profile=high" `
    -F "file=@$sourceVideo;type=video/mp4" `
    "$ApiUrl/api/videos/compressions" | ConvertFrom-Json

$jobId = $createResponse.id
if (-not $jobId) {
    throw "Compression job was not created"
}

$deadline = (Get-Date).AddMinutes(2)
do {
    Start-Sleep -Seconds 2
    $job = Invoke-RestMethod -Uri "$ApiUrl/api/videos/compressions/$jobId"
    if ($job.status -eq "failed") {
        throw "Compression failed: $($job.message)"
    }
    if ($job.status -eq "completed") {
        break
    }
} while ((Get-Date) -lt $deadline)

if ($job.status -ne "completed") {
    throw "Compression did not complete in time"
}

curl.exe -s -L "$ApiUrl/api/videos/compressions/$jobId/download" -o $resultVideo

if (-not (Test-Path $resultVideo) -or (Get-Item $resultVideo).Length -le 0) {
    throw "Downloaded result is empty"
}

Write-Host "Smoke passed"
Write-Host "Source:     $sourceVideo"
Write-Host "Compressed: $resultVideo"
