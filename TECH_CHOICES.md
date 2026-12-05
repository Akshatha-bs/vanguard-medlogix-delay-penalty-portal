# Why I Chose This (TECH_CHOICES.md)

Project: Vanguard MedLogix Contract and Delay Penalty Portal, Version 1.0
Technologies: **Java 17**, **CSV files** for storage, **Git** for history. Nothing else.

## (a) Why I picked CSV files for storage
- The client already sends delivery logs as CSV, so the same format goes in and out. No conversion step.
- Anyone on the Operations team can open `deliveries.csv` or `audit_log.csv` in Excel and check my numbers. For a payout dispute with a hospital, this is a real advantage.
- Java reads and writes files with no extra library, so there is nothing to install and nothing to break on the client's computer.
- The audit trail is a file that I only add lines to, never edit. That is easy to explain and easy to trust.
- To keep data safe, I write a temporary file and then rename it, so a crash while saving cannot damage the old file.
- For money I use `BigDecimal`, not `double`, so a 5% penalty on 999.99 is exactly 50.00.

## (b) One alternative I considered and skipped
**SQLite (a small database) through JDBC.** It would give me queries and unique keys. I skipped it because it needs an extra driver library and setup, and I am not confident enough with JDBC to explain it in depth. With a few hundred deliveries a day, CSV is enough, and I would rather deliver a version I can fully defend.

## (c) What breaks if the daily data grows 10x
- **Memory and start-up time:** the program reads every delivery into memory at start. With ten times the data it starts slower and uses much more memory.
- **Saving:** each upload rewrites the whole `deliveries.csv`. A large file makes every upload slow.
- **Duplicate check:** it relies on an in-memory list of all IDs, which grows with the data.
- **Two people at once:** if two copies of the program run on the same files, the last save wins and data can be lost. A file has no locking.
- **Searching:** reports scan every row because there are no indexes.

**What I would do then:** move to a database such as PostgreSQL with a unique key on `delivery_id` (so duplicates are blocked by the database itself), indexes on vendor and contract, and read the input file in small batches instead of all at once.
