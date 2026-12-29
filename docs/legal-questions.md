# Questions for the lawyer

The site shows draft terms (`/fr/terms`) and a draft privacy text (`/fr/privacy`), in French, Arabic and English. They describe what the system
really does. When they are approved, set `LEGAL_TEXTS_APPROVED` to that day; until then the pages say "draft" and the site refuses to start in production.
The words are in `frontend/traveler-web/src/legal/`.

## Terms

1. May the site collect the money for the providers and send it on later, and what must the terms say about it?
2. Is the site an intermediary, or a travel agency that needs a licence? The draft says that the contract for the outing is between the traveler and
   the provider.
3. Does the traveler have a right to withdraw from an online purchase (law 2000-83), or is an outing on a fixed date an exception? The draft gives only
   the cancellation rule of the activity.
4. Is a link to the terms next to the "book" button enough, or must the traveler tick a box?
5. Who is liable for an accident, and must the provider prove an insurance?
6. Which law, which court, and is a mediator required?
7. Which language counts if the three texts differ?
8. Do providers need a contract of their own (commission, payout, suspension) instead of a part of the terms?
   When we suspend one, the reason is in our log and given on request. Must it be sent in writing at once?
9. Which details of the owner must the Contact page show?

## Personal data

10. The declaration to the INPDP, and a permission if data is kept outside Tunisia (law 2004-63).
11. Is it right to keep the personal details for a year after an account is closed, so that it can be restored?
12. How long must bookings, payments and what was paid to a provider be kept, and with which names? Today they are kept without a time limit, but
    without a name once the account is erased. That may be too little for the accounts: the name of a closed provider and the bank details are erased after a year.
13. How long may the audit log and the history of changes be kept? Today without a time limit; changed personal details are named there without their value.
14. The documents of providers: identity document, registration, sea permit. How long may they stay after the approval?
15. The email company and the payment company receive personal data. Which contracts are needed, and must the text name them?
16. From which age may somebody book, and what about the data of children? Today only their number is kept.
17. "Near me" uses a position rounded to about one kilometre, only after a click, and stores nothing. Is the text about it in the privacy page enough?

## Trips with nights and partners (milestone 12b)

18. Which licence must a provider have for a trip with nights that includes a place to sleep and meals, how long is it valid, and must the site hold one itself?
19. A hotel receives a part of our commission when its link brings a booking. Is that allowed, which contract does it need, and what must the traveler be told?
20. We want to remember for 7 days which hotel sent a visitor, in a cookie, only after the visitor agreed. Without an answer the link counts only during that visit. Is that right?
