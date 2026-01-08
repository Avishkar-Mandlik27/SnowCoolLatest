<#
PowerShell script to prepare repository and push to GitHub.

Usage (PowerShell):
  # Option A: use GITHUB_TOKEN environment variable (recommended)
  $env:GITHUB_TOKEN = 'ghp_xxx...'
  ./push-to-github.ps1 -RepoUrl 'https://github.com/vishalsableinnovativsoft/SnowCoolBackend.git'

  # Option B: use SSH (ensure your SSH key is added to GitHub)
  ./push-to-github.ps1 -RepoUrl 'git@github.com:vishalsableinnovativsoft/SnowCoolBackend.git'

What it does:
- Creates a sensible .gitignore (if missing)
- Creates src/main/resources/application.properties.template by replacing secrets with placeholders
- Initializes git if not present
- Commits all files (after templating)
- Pushes to the provided repo URL using GITHUB_TOKEN (HTTPS) or SSH

Security:
- Do NOT store real secrets in the repo. This script will replace some common secrets in the template, but you MUST verify and rotate any secrets previously committed.
#>

param(
    [string] $RepoUrl = 'git@github.com:vishalsableinnovativsoft/SnowCoolBackend.git'
)

Write-Host "Preparing repository for push..."
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

# 1) Create .gitignore if missing
$gitignore = Join-Path $root '.gitignore'
if (-not (Test-Path $gitignore)) {
    @'
# Maven / Java
/target
*.log

# IDE
/.idea
*.iml
.vscode/

# OS
Thumbs.db
.DS_Store

# application properties (keep local secrets out of VCS)
/src/main/resources/application.properties
/src/main/resources/application-prod.properties
.env

# uploads and generated artifacts
/uploads
'@ | Out-File -FilePath $gitignore -Encoding UTF8 -Force
    Write-Host "Created .gitignore"
} else {
    Write-Host ".gitignore already exists"
}

# 2) Create sanitized template of application.properties
$props = Join-Path $root 'src\main\resources\application.properties'
$tpl = Join-Path $root 'src\main\resources\application.properties.template'
if (Test-Path $props) {
    $content = Get-Content $props -Raw
    # Replace common secret patterns with placeholders
    $content = $content -replace '(?m)^spring\.mail\.password\s*=.*', 'spring.mail.password=${SMTP_APP_PASSWORD}'
    $content = $content -replace '(?m)^jwt\.secret\s*=.*', 'jwt.secret=${JWT_SECRET}'
    $content = $content -replace '(?m)^openai\.api\.key\s*=.*', 'openai.api.key=${OPENAI_API_KEY}'
    Set-Content -Path $tpl -Value $content -Encoding UTF8
    Write-Host "Created application.properties.template (secrets replaced with placeholders)"
} else {
    Write-Host "No application.properties found at $props — skipping template generation"
}

# 3) Initialize git if necessary
if (-not (Test-Path (Join-Path $root '.git'))) {
    Write-Host "Initializing new git repository..."
    git init | Out-Null
} else {
    Write-Host "Git repository already initialized"
}

# 4) Add files and commit
Write-Host "Adding files to git index..."
git add -A

# If there are no staged changes, skip commit
$status = git status --porcelain
if ([string]::IsNullOrWhiteSpace($status)) {
    Write-Host "No changes to commit"
} else {
    git commit -m "Prepare project for push: sanitize configs, add .gitignore" || Write-Host "Commit may have failed (nothing to commit)"
}

# 5) Set remote and push
# If GITHUB_TOKEN is present, prefer HTTPS with token
if ($env:GITHUB_TOKEN -and $env:GITHUB_TOKEN.Trim() -ne '') {
    Write-Host "GITHUB_TOKEN found — using HTTPS push"
    # Build URL with token — using token as username for https auth
    $httpsUrl = $RepoUrl
    if ($httpsUrl -notmatch '^https://') {
        # transform git@github.com:owner/repo.git -> https://github.com/owner/repo.git
        if ($RepoUrl -match '^git@github.com:(.+)$') { $path = $Matches[1]; $httpsUrl = "https://github.com/$path" }
    }
    # Prepend token to URL (username:@host) — use x-access-token as username for better compatibility
    $pushUrl = $httpsUrl -replace '^https://', "https://$($env:GITHUB_TOKEN)@"
    git remote remove origin 2>$null | Out-Null
    git remote add origin $pushUrl
    git branch -M main
    Write-Host "Pushing to $httpsUrl (via token)..."
    git push -u origin main
} else {
    Write-Host "No GITHUB_TOKEN found — attempting SSH push to: $RepoUrl"
    # assume SSH URL was provided
    git remote remove origin 2>$null | Out-Null
    git remote add origin $RepoUrl
    git branch -M main
    Write-Host "Pushing to $RepoUrl (SSH)..."
    git push -u origin main
}

Write-Host "Done. Verify the repository on GitHub to ensure everything was uploaded."
