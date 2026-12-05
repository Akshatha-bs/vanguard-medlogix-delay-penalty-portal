# 3-Minute Client Pitch (plain English, for a non-technical manager)

Speak slowly. About 3 minutes. Show the screen only where it says [SHOW].

## 1. The problem (30 seconds)
"Vanguard MedLogix manages more than 40 hospital supply contracts. When a delivery is late, the vendor's payment should be reduced by 5 percent. Today this is tracked by hand in spreadsheets and emails. That causes mistakes, arguments with hospitals about bills, and about 15 percent of revenue is lost. The Operations Head cannot easily say who owes what."

## 2. What my tool does (60 seconds)
"My tool does four things.
First, it reads the delivery file: when each delivery was promised and when it really arrived. [SHOW: load sample-data/deliveries_day1.csv]
Second, it decides automatically if a delivery was late. If it was, it takes 5 percent off that delivery's payment. Even one minute late counts, and a delivery that arrives exactly on time is fine.
Third, it prepares a payout statement for each vendor: total payment, penalty, and the final amount to pay. [SHOW: option 4]
Fourth, it keeps a record of every decision, so if a vendor or hospital questions a number, we can show exactly how it was calculated. [SHOW: option 8]
Everything is saved, so closing the program loses nothing."

## 3. Edge cases, the part that protects the business (60 seconds)
"Real files are messy, so I made sure the tool does not crash or guess.
If the same delivery appears twice, even in a different file or with a different letter case, it is counted only once. If the second copy has different numbers, it is flagged so someone can check, and the original is kept. Loading the same file twice never pays a vendor twice. [SHOW: load day1 again, 0 accepted]
If a delivery has no time, a negative payment, a payment that is not a number, or a wrong date, it is not used for payment. It is put on a rejected list with a clear reason, and the other good rows continue. [SHOW: option 9]
Once the data is corrected, it can be loaded again."

## 4. Business value and next steps (30 seconds)
"This gives the Operations Head one clear report, fewer billing disputes, and no penalty is missed. I made two assumptions that I would like you to confirm: that the promised time has no grace period, and that the penalty is 5 percent of that delivery's payment, once per delivery. Next steps would be a database for larger volumes, and a report per hospital contract."

## Questions the manager may ask
- **What if a delivery is only a few minutes late?** It is late by the rule. If you want a grace period, it is one number to change.
- **Can you prove a number?** Yes, the audit trail shows the promised time, actual time, payment, penalty and net for every delivery.
- **What if the file is wrong?** Bad rows are rejected with a reason and good rows are still processed.
- **Will it handle more data?** It works for hundreds of deliveries a day. At ten times that, I would move to a database.
