param([switch]$Apply)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    # Pin the Windows Docker Desktop pipe, independent of the active Docker context.
    $engine = 'npipe:////./pipe/dockerDesktopLinuxEngine'
    $compose = @('--host', $engine, 'compose', '-f', 'docker-compose.yml')
    if ($env:DOCKER_CONTEXT) { throw 'Clear DOCKER_CONTEXT in this shell before using the local reset.' }
    $config = docker @compose config --format json | ConvertFrom-Json
    $project = $config.name
    $expected = $config.volumes.mysql_data.name
    $dataMount = @($config.services.mysql.volumes | Where-Object target -eq '/var/lib/mysql')
    if ($LASTEXITCODE -or !$project -or $expected -cne "${project}_mysql_data" -or
        $dataMount.Count -ne 1 -or $dataMount[0].source -cne 'mysql_data' -or
        $dataMount[0].type -ne 'volume' -or $config.services.mysql.environment.MYSQL_DATABASE -cne 'bootfeet_db') {
        throw 'Cannot verify the BootFete Compose database configuration.'
    }
    Write-Host "Local Compose project $project | expected MySQL volume $expected"
    $id = @(docker @compose ps -q mysql)
    if ($LASTEXITCODE -or $id.Count -ne 1) { throw 'One running local BootFete MySQL container is required.' }
    $container = $id[0]
    if ($PSVersionTable.PSVersion -lt [version]'7.3') { throw 'Run with PowerShell 7.3 or later.' }
    $mounts = docker --host $engine inspect --format '{{json .Mounts}}' $container
    $mount = @($mounts | ConvertFrom-Json | Where-Object Destination -eq '/var/lib/mysql')
    if ($LASTEXITCODE -or $mount.Count -ne 1 -or $mount[0].Type -ne 'volume' -or $mount[0].Name -cne $expected) {
        throw "Expected $expected at /var/lib/mysql, found '$($mount.Name)'. No changes made."
    }
    $client = 'test "$MYSQL_DATABASE" = bootfeet_db && export MYSQL_PWD="$MYSQL_PASSWORD" && exec mysql --no-defaults -u "$MYSQL_USER" --batch --skip-column-names bootfeet_db'
    function Invoke-LocalStudentQuery([string]$Sql) {
        $Sql | docker --host $engine exec -i $container sh -ec $client
        if ($LASTEXITCODE) { throw 'Local MySQL operation failed. Check the output above.' }
    }
    $studentUsers = "SELECT u.id FROM users u JOIN roles r ON r.id=u.role_id WHERE r.name='STUDENT'"
    $summary = "SELECT DATABASE(),(SELECT COUNT(*) FROM students),(SELECT COUNT(*) FROM registrations),(SELECT COUNT(*) FROM ($studentUsers) su),(SELECT COUNT(*) FROM attempts);"
    $version = Invoke-LocalStudentQuery 'SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success=1;'
    if ($version -notin '24','25') { throw 'Expected BootFete schema version 24 or 25. No changes made.' }
    $tables = 'attempt_decisions','violations','answers','results','attempts','student_event','registration_conflicts','form_delivery_keys','form_delivery_receipts','registrations','team_members','teams','students'
    $required = $tables + @('audit_logs','notifications','messages','users','roles','events','questions','tests')
    $names = ($required | ForEach-Object { "'$_'" }) -join ','
    $found = Invoke-LocalStudentQuery "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND engine='InnoDB' AND table_name IN ($names);"
    if ($found -ne [string]$required.Count) { throw 'Missing or non-transactional reset tables. No changes made.' }
    Write-Host 'Database | students | registrations | student accounts | attempts'
    Invoke-LocalStudentQuery $summary
    if (!$Apply) { Write-Host 'Preview only. Use -Apply to reset.'; return }
    $running = @(docker @compose ps --services --status running | Where-Object { $_ -match '^backend-[123]$' })
    if ($LASTEXITCODE) { throw 'Could not verify local services.' }
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $folder = Join-Path $PSScriptRoot '.local-backups'
    New-Item -ItemType Directory -Path $folder -Force | Out-Null
    $backup = Join-Path $folder "before-local-student-reset-$stamp.sql"
    if (Test-Path -LiteralPath $backup) { throw 'Backup already exists.' }
    try {
        if ($running.Count) {
            docker @compose stop @running
            if ($LASTEXITCODE) { throw 'Could not pause local writers.' }
        }
        $tmp = "/tmp/bootfete-$stamp.sql"
        $dump = 'umask 077; export MYSQL_PWD="$MYSQL_PASSWORD"; mysqldump --single-transaction --no-tablespaces --set-gtid-purged=OFF -u "$MYSQL_USER" bootfeet_db > "$1"; sha256sum "$1"'
        $digest = docker --host $engine exec $container sh -ec $dump sh $tmp
        if ($LASTEXITCODE -or !$digest) { throw 'Backup failed.' }
        docker --host $engine cp "${container}:$tmp" $backup
        if ($LASTEXITCODE -or (Get-FileHash -LiteralPath $backup).Hash -ne ($digest -split ' ')[0] -or
            (Get-Content -LiteralPath $backup -Tail 1) -notmatch 'Dump completed') { throw 'Backup verification failed.' }
        Write-Host "Verified local backup $backup"
        docker --host $engine exec $container rm -- $tmp
        if ($LASTEXITCODE) { throw 'Could not remove temporary container backup.' }
        $deletes = ($tables | ForEach-Object { "DELETE FROM $_;" }) -join "`n"
        $remaining = ($tables | ForEach-Object { "(SELECT COUNT(*) FROM $_)" }) -join '+'
        $protected = "SELECT (SELECT COUNT(*) FROM users WHERE id NOT IN ($studentUsers)),(SELECT COUNT(*) FROM events),(SELECT COUNT(*) FROM questions),(SELECT COUNT(*) FROM tests)"
        Invoke-LocalStudentQuery @"
CREATE TEMPORARY TABLE reset_guard (ok INT NOT NULL PRIMARY KEY);
INSERT INTO reset_guard VALUES (0);
START TRANSACTION;
$protected INTO @staff,@events,@questions,@tests;
UPDATE audit_logs SET details='Student data removed', reason=NULL, entity_id=NULL,
  actor_user_id=IF(actor_user_id IN ($studentUsers),NULL,actor_user_id)
  WHERE actor_role='STUDENT' OR actor_user_id IN ($studentUsers)
  OR entity_type IN ('STUDENT','REGISTRATION','ATTEMPT','ANSWER')
  OR (entity_type='USER' AND entity_id IN ($studentUsers));
DELETE FROM notifications WHERE user_id IN ($studentUsers);
DELETE FROM messages WHERE registration_id IS NOT NULL OR sender_user_id IN ($studentUsers) OR recipient_user_id IN ($studentUsers);
$deletes
DELETE u FROM users u JOIN roles r ON u.role_id=r.id WHERE r.name='STUDENT';
-- Duplicate key aborts the batch before commit if any check fails.
INSERT INTO reset_guard SELECT IF(($remaining)=0 AND NOT EXISTS ($studentUsers)
 AND (SELECT COUNT(*) FROM users)=@staff AND (SELECT COUNT(*) FROM events)=@events
 AND (SELECT COUNT(*) FROM questions)=@questions AND (SELECT COUNT(*) FROM tests)=@tests,1,0);
COMMIT;
$summary
"@
    } finally {
        if ($running.Count) {
            docker @compose start @running
            if ($LASTEXITCODE) { throw 'Check the local backend services. Restart failed.' }
        }
    }
} finally { Pop-Location }
