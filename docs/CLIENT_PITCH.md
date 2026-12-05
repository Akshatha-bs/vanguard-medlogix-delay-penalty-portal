# 3-minute explanation (with the technical approach)



Vanguard MedLogix runs more than 40 hospital supply contracts. When a delivery is late, the vendor's payment should be cut by 5 percent, but today this is tracked in spreadsheets and emails. That causes mistakes, billing disputes with hospitals, and about 15 percent of revenue is lost.



My solution is a tool for the Operations team. It reads the delivery file, compares the promised and actual delivery times, and automatically applies a flat 5 percent penalty to any late delivery. It then prepares a payout statement for each vendor showing total payment, penalty and the final amount to pay. Every decision is recorded in an audit trail, and everything is saved, so nothing is lost when the program closes.



Technically, I built it in core Java with no extra libraries. Data is stored in CSV files, because the client already sends CSV, Excel can open it, and it needs no database setup. I used exact decimal numbers for money, so a penalty on 999.99 is exactly 50.00. The code is split by job: one class checks each row, one class holds the penalty rule, one class saves files, and the menu only asks them. If the client changes the rule, I change one place. I also wrote automatic tests and built it in small Git commits.



Real data is messy, so I protected the edge cases. A duplicate delivery ID is counted only once, even if the same file is loaded twice. Rows with a missing time, a negative payment or a wrong format are rejected with a clear reason, and the good rows continue.



The result is one clear report, fewer disputes, and no missed penalties. I made two assumptions that I would like you to confirm: no grace period, and one penalty per delivery. At ten times the data, I would move to a database. Let me show it live.

