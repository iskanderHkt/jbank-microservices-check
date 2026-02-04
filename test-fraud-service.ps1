# Test script for fraud-service verification
# Run in PowerShell: .\test-fraud-service.ps1

$ErrorActionPreference = "Continue"
$baseUrl = "http://localhost"

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  FRAUD-SERVICE VERIFICATION TESTS" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# ============ PHASE 1: CREATE TEST DATA ============
Write-Host "PHASE 1: Creating test users and accounts" -ForegroundColor Yellow
Write-Host "----------------------------------------"

# Create User 1
Write-Host "`n[1/4] Creating User 1 (Alice)..."
$user1Response = curl -s -X POST "$baseUrl`:8081/api/users" `
    -H "Content-Type: application/json" `
    -d '{"username": "alice_fraud_test", "password": "password123"}'
Write-Host $user1Response
$user1 = $user1Response | ConvertFrom-Json
$user1Id = $user1.id
Write-Host "User 1 ID: $user1Id" -ForegroundColor Green

# Create User 2
Write-Host "`n[2/4] Creating User 2 (Bob)..."
$user2Response = curl -s -X POST "$baseUrl`:8081/api/users" `
    -H "Content-Type: application/json" `
    -d '{"username": "bob_fraud_test", "password": "password123"}'
Write-Host $user2Response
$user2 = $user2Response | ConvertFrom-Json
$user2Id = $user2.id
Write-Host "User 2 ID: $user2Id" -ForegroundColor Green

# Create Account 1 for Alice (high balance for testing)
Write-Host "`n[3/4] Creating Account for Alice (balance: 500000)..."
$acc1Response = curl -s -X POST "$baseUrl`:8081/api/accounts/user/$user1Id" `
    -H "Content-Type: application/json" `
    -d '{"accountType": "CHECKING", "currency": "USD", "initialBalance": 500000}'
Write-Host $acc1Response
$acc1 = $acc1Response | ConvertFrom-Json
$acc1Id = $acc1.id
Write-Host "Account 1 ID: $acc1Id" -ForegroundColor Green

# Create Account 2 for Bob
Write-Host "`n[4/4] Creating Account for Bob..."
$acc2Response = curl -s -X POST "$baseUrl`:8081/api/accounts/user/$user2Id" `
    -H "Content-Type: application/json" `
    -d '{"accountType": "CHECKING", "currency": "USD", "initialBalance": 1000}'
Write-Host $acc2Response
$acc2 = $acc2Response | ConvertFrom-Json
$acc2Id = $acc2.id
Write-Host "Account 2 ID: $acc2Id" -ForegroundColor Green

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "PHASE 2: Testing Fraud Rules" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor Cyan

# ============ TEST 1: CRITICAL_AMOUNT (10 pts) -> BLOCKED ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 1] CRITICAL_AMOUNT Rule (amount >= 50000)" -ForegroundColor Magenta
Write-Host "Expected: BLOCKED (score >= 10)" -ForegroundColor DarkGray
Write-Host "Transfer: 55000 USD"

$test1 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 55000, `"description`": `"Test CRITICAL_AMOUNT`"}"
Write-Host "Response: $test1"
if ($test1 -match "BLOCKED" -or $test1 -match "blocked") {
    Write-Host "RESULT: PASSED - Transaction was BLOCKED" -ForegroundColor Green
} else {
    Write-Host "RESULT: Check response above" -ForegroundColor Yellow
}

# ============ TEST 2: LARGE_AMOUNT + ROUND_AMOUNT + NEW_RECIPIENT ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 2] LARGE_AMOUNT + ROUND_AMOUNT + NEW_RECIPIENT" -ForegroundColor Magenta
Write-Host "Expected: MANUAL_REVIEW (1+3+1 = 5 pts)" -ForegroundColor DarkGray
Write-Host "Transfer: 10000 USD (first transfer to this recipient)"

$test2 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 10000, `"description`": `"Test combo rules`"}"
Write-Host "Response: $test2"

# ============ TEST 3: ROUND_AMOUNT only (no NEW_RECIPIENT) ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 3] ROUND_AMOUNT + LARGE_AMOUNT (repeat transfer)" -ForegroundColor Magenta
Write-Host "Expected: APPROVED or MANUAL_REVIEW (3+1 = 4 pts, no NEW_RECIPIENT)" -ForegroundColor DarkGray
Write-Host "Transfer: 15000 USD"

$test3 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 15000, `"description`": `"Test without new recipient`"}"
Write-Host "Response: $test3"

# ============ TEST 4: Small non-round amount ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 4] Small non-round amount" -ForegroundColor Magenta
Write-Host "Expected: APPROVED (0 pts - no rules triggered)" -ForegroundColor DarkGray
Write-Host "Transfer: 150 USD"

$test4 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 150, `"description`": `"Small transfer`"}"
Write-Host "Response: $test4"

# ============ TEST 5: HIGH_VELOCITY (6+ transactions) ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 5] HIGH_VELOCITY Rule (6+ transactions/hour)" -ForegroundColor Magenta
Write-Host "Expected: After 6 transactions -> HIGH_VELOCITY triggers (3 pts)" -ForegroundColor DarkGray
Write-Host "Making rapid transfers..."

for ($i = 1; $i -le 5; $i++) {
    Write-Host "  Transfer $i of 5 (100 USD)..." -NoNewline
    $resp = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
        -H "Content-Type: application/json" `
        -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 100, `"description`": `"Velocity test $i`"}"
    if ($resp -match "COMPLETED" -or $resp -match "id") {
        Write-Host " OK" -ForegroundColor Green
    } else {
        Write-Host " $resp" -ForegroundColor Yellow
    }
}

Write-Host "`n  Transfer 6 (should trigger HIGH_VELOCITY)..."
$test5 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 100, `"description`": `"Velocity test 6`"}"
Write-Host "Response: $test5"

# ============ TEST 6: EXTREME_VELOCITY (11+ transactions) ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 6] EXTREME_VELOCITY Rule (11+ transactions/hour)" -ForegroundColor Magenta
Write-Host "Expected: BLOCKED (10 pts)" -ForegroundColor DarkGray
Write-Host "Making more rapid transfers to reach 11..."

for ($i = 7; $i -le 10; $i++) {
    Write-Host "  Transfer $i of 11 (50 USD)..." -NoNewline
    $resp = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
        -H "Content-Type: application/json" `
        -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 50, `"description`": `"Extreme velocity test $i`"}"
    if ($resp -match "COMPLETED" -or $resp -match "id") {
        Write-Host " OK" -ForegroundColor Green
    } elseif ($resp -match "MANUAL_REVIEW") {
        Write-Host " MANUAL_REVIEW" -ForegroundColor Yellow
    } else {
        Write-Host " $resp" -ForegroundColor Yellow
    }
}

Write-Host "`n  Transfer 11 (should trigger EXTREME_VELOCITY -> BLOCKED)..."
$test6 = curl -s -X POST "$baseUrl`:8082/api/transactions/transfer" `
    -H "Content-Type: application/json" `
    -d "{`"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 50, `"description`": `"Extreme velocity test 11`"}"
Write-Host "Response: $test6"
if ($test6 -match "BLOCKED" -or $test6 -match "blocked") {
    Write-Host "RESULT: PASSED - EXTREME_VELOCITY triggered BLOCKED" -ForegroundColor Green
}

# ============ TEST 7: Direct fraud-service API test ============
Write-Host "`n" -NoNewline
Write-Host "[TEST 7] Direct fraud-service API call" -ForegroundColor Magenta
Write-Host "Testing POST /api/fraud/check directly"

$directTest = curl -s -X POST "$baseUrl`:8083/api/fraud/check" `
    -H "Content-Type: application/json" `
    -d "{`"transactionId`": `"11111111-1111-1111-1111-111111111111`", `"fromAccountId`": `"$acc1Id`", `"toAccountId`": `"$acc2Id`", `"amount`": 60000, `"isNewRecipient`": true, `"averageTransferAmount`": 1000}"
Write-Host "Response: $directTest"

# ============ PHASE 3: Check fraud statistics ============
Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "PHASE 3: Fraud Statistics" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor Cyan

Write-Host "`nGetting last month statistics from fraud-service..."
$stats = curl -s "$baseUrl`:8083/api/admin/fraud/statistics/last-month"
Write-Host $stats

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "  TESTS COMPLETED" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "`nSummary of fraud rules tested:"
Write-Host "  1. CRITICAL_AMOUNT (>= 50000) -> BLOCKED"
Write-Host "  2. LARGE_AMOUNT (10000-50000) -> +1 pt"
Write-Host "  3. ROUND_AMOUNT (divisible by 1000) -> +3 pts"
Write-Host "  4. NEW_RECIPIENT (first transfer) -> +1 pt"
Write-Host "  5. HIGH_VELOCITY (6-10 tx/hour) -> +3 pts"
Write-Host "  6. EXTREME_VELOCITY (11+ tx/hour) -> BLOCKED"
Write-Host "  7. Direct API check"
Write-Host "`nNote: NIGHT_TRANSACTION and UNUSUAL_AMOUNT require specific conditions"
Write-Host "(night hours 02:00-05:00 and transaction history for average calculation)"
