# Vanguard MedLogix - Contract and Delay Penalty Portal (Version 1.0)

MindMatrix Industry Simulation, Track A. Core Java 17, CSV file storage, Git. No external libraries.

## How to run (Windows PowerShell)

    cd VanguardPortal                     # the folder that contains src, tests, sample-data
    javac -d out src\*.java
    java -cp out Main                     # data is saved in the folder "data"

Run the self-check (prints PASS or FAIL for every rule, 39 checks):

    javac -d out src\*.java tests\TrackATest.java
    java -cp out TrackATest

## What the brief asked for, and where it is

| Brief | What the program does | Where |
|---|---|---|
| a. Delivery log ingestion | Option 1 reads a CSV file, option 2 adds one delivery by hand. Both use the same checks. Everything accepted is saved. | DeliveryService, DeliveryParser, DeliveryStore |
| b. Delay and penalty | A delivery that arrives after its promised time is LATE and loses a flat 5% of its payout. | DelayPenaltyRule |
| c. Vendor payout statement and audit trail | Option 4: per-vendor gross, penalty and net payable plus totals. Option 5: one vendor in detail. Option 8: audit trail. Everything is saved and survives a restart. | ReportService, AuditLog |
| d. Edge cases | Duplicate IDs, missing timestamps, negative payouts (and more) are rejected with a reason and never crash the program. | DeliveryParser, DeliveryService |

Extra: option 6 late deliveries report, option 7 contract delay summary (useful for hospital billing disputes), option 9 rejected and duplicate records.

## Input file format

    delivery_id,contract_id,vendor,scheduled_time,actual_time,payout_amount
    D-1003,CNT-102,MedSupply Co,2026-12-01 11:00,2026-12-01 11:01,12000

- scheduled_time is the promised time. Times look like yyyy-MM-dd HH:mm.
- payout_amount may be written 75000, 75,000 or Rs.75000.
- A vendor name with a comma must be in quotes, for example "Gupta, Rao & Sons".

## Edge cases handled

| Case | What happens |
|---|---|
| Same delivery ID twice (same file, an earlier file, or different letter case) | Counted once. The later row is listed as DUPLICATE. If its numbers differ, it says so and the original is kept. |
| Same file loaded twice | 0 accepted, nothing is counted twice |
| Missing scheduled or actual time | Rejected: "Missing actual_time" |
| Negative payout | Rejected: "Negative payout (-5000) is not allowed" |
| Payout not a number, wrong date format, wrong number of columns, missing or bad ID, missing contract or vendor | Rejected with a clear reason |
| Pure junk file, missing file, blank lines, header row, Excel BOM | No crash. Clear message, blank lines skipped, header skipped |
| Early delivery, exactly on time | Not late, no penalty |
| Late across midnight | Counted correctly (23:50 to 00:10 is 20 minutes late) |
| Zero payout | Accepted, late, penalty 0 |
| Saving fails | The batch is undone in memory, so memory and file stay the same |

A rejected row is not stored, so once it is corrected it can be loaded again.

## Files the program writes (in the data folder)

- deliveries.csv: every accepted delivery with delay, penalty and net payable (rewritten safely using a temporary file and a rename)
- audit_log.csv: APPEND-ONLY. One line per decision: ACCEPTED, REJECTED or DUPLICATE, with the reason or the full calculation

## Classes (one job each)

| Class | Job |
|---|---|
| Main | Starts the program |
| ConsoleUI | Menus, typing and printing. No rules |
| DeliveryService | Reads rows, checks duplicates, calculates, saves, writes the audit |
| DeliveryParser | Checks one row (missing timestamp, negative payout...) |
| DelayPenaltyRule | The 5% late rule, in one place |
| ReportService | Vendor statements, late list, contract summary |
| DeliveryStore, AuditLog, CsvUtil | The only classes that touch files |
| Delivery, PenaltyResult, ProcessedDelivery, AuditEntry, IngestReport | The data (Java records are short classes that only hold values) |

## Assumptions (the brief does not say - confirm with the client)

| Question | What the code assumes | Where to change |
|---|---|---|
| What is the "promised SLA window"? | scheduled_time is the promised time, no grace period | DelayPenaltyRule.GRACE_MINUTES |
| Is the penalty per delivery? | Yes, 5% of that delivery's payout, applied once | DelayPenaltyRule |
| Rounding | To 2 decimals, half up | DelayPenaltyRule |
| Missing timestamp | Reject the row (not treated as "not delivered yet") | DeliveryParser |
| Zero payout | Accepted | DeliveryParser |
| Duplicate ID | First record wins; later ones are reported, never replace it | DeliveryService |

## Known limits (be honest about them)

- Data is read fully into memory and deliveries.csv is rewritten on each upload. Fine for hundreds of deliveries, slow at 10x (see TECH_CHOICES.md).
- Two copies of the program on the same files can overwrite each other.
- There is no way yet to correct or cancel an accepted delivery (a Version 2 idea).

## Demo script for Thursday (about 4 minutes)

Use a clean copy: delete the data folder first (Remove-Item -Recurse data).

1. Option 1, type sample-data/deliveries_day1.csv. Show the ingest report: 12 accepted (6 late), 3 duplicates, 7 rejected, penalty Rs.7,100.
2. Option 4: vendor payout statement. Point at one late delivery's penalty.
3. Option 5, vendor "MedSupply Co": show the lines, promised vs actual, 5% penalty on D-1003 (1 minute late).
4. Option 1 again with the SAME file: 0 accepted, nothing counted twice.
5. Option 9: rejected records with reasons (missing time, negative payout, bad date...).
6. Option 1 with sample-data/deliveries_day2.csv: 4 new, 2 duplicates ignored.
7. Option 8: audit trail. Exit, start again, option 4: the same numbers are still there.
8. Then give the 3-minute pitch (docs/CLIENT_PITCH.md).

## Git: build it in small steps (feat:, fix:, docs:)

Each step below compiles on its own, so every commit is a working state. Type or at least read each file as you add it, then commit. Do NOT add everything in one commit. If you find a real bug while testing, fix it in its own commit starting with "fix:".

    git init
    git add .gitignore README.md
    git commit -m "docs: add project README stub and gitignore"
    git add src/Delivery.java src/ValidationException.java src/PenaltyResult.java
    git commit -m "feat: add Delivery data model and validation error"
    git add src/DelayPenaltyRule.java
    git commit -m "feat: add 5% delay penalty rule with BigDecimal money"
    git add src/CsvUtil.java src/DeliveryParser.java
    git commit -m "feat: parse and validate delivery rows (missing time, negative payout)"
    git add src/ProcessedDelivery.java src/DeliveryStore.java
    git commit -m "feat: save and load processed deliveries in deliveries.csv"
    git add src/AuditEntry.java src/AuditLog.java
    git commit -m "feat: add append-only audit log"
    git add src/IngestReport.java src/DeliveryService.java
    git commit -m "feat: ingest files with duplicate protection and penalty calculation"
    git add src/ReportService.java
    git commit -m "feat: vendor payout statement, late report and contract summary"
    git add src/ConsoleUI.java src/Main.java
    git commit -m "feat: add console menu for the Operations team"
    git add tests sample-data
    git commit -m "test: add self-checks and sample delivery files"
    git add TECH_CHOICES.md docs
    git commit -m "docs: add TECH_CHOICES and client pitch script"

(Run git log --oneline to show the history in the interview.)

## The 4 mandatory expectations

1. Pruned 1-page resume with at most 3 core technologies: Java, CSV files, Git (all used here).
2. TECH_CHOICES.md: in this folder.
3. Clean Git history: follow the steps above.
4. 3-minute client pitch: docs/CLIENT_PITCH.md.
