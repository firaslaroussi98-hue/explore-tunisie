# ADR-0032: An assistant that sorts messages and never writes an answer

**Status:** Accepted, 2026-12-30. The owner approved the plan of milestone 13a with its decisions, marked "owner" here. The brief left an AI planner out of the first version;
the owner added it on 2026-12-28.

## What it does

- A visitor writes one message in French, Arabic, English or Tunisian dialect. The assistant either opens our normal search with filters, or shows one of the answers that we wrote, or says that
  it does not know and points to the contact page (owner).
- **The model writes no text that anybody reads.** It only chooses: a topic from a fixed list, and for a search a theme, a number of people, a highest price and a day. In a test a model that wrote its own answers
  repeated "all bookings are free today" because a message told it to. One that chooses cannot.
- Activities, prices and free places come from the normal search, never from the model. It cannot book, cancel, pay or read anything about a person (owner).
- Our own code works out dates ("Saturday") and recognises places. A place counts only when it stands in the message; one that the site does not have is searched as a word.
- Our code also corrects what the model often gets wrong: days in dialect, digits that are letters ("3la"), and "culture" for a town alone.
- The button says that it is an AI and can be wrong, and the filters can be seen and changed (owner).

## The service

- `assistant-service` is a service of its own, without a database, without Kafka and without a login. It reads the public list of places from catalog-service, like any visitor. Nothing depends on it: when it is slow or off,
  the page offers the normal search with the words of the visitor.
- The model is Gemma 4 E2B (Apache 2.0), run by `llama.cpp` on our own machine (owner: free, not Claude, no outside service). Its container has no way to the internet and is reached by assistant-service only.
- It answers in one short line whose form is fixed by a grammar, not in JSON. That is half as long and twice as fast (5 to 7 seconds for a search on the computer of the owner with everything running, and 1 to 2 for most questions), and nearly as often right:
  157 of 178 test sentences instead of 160.
- Few messages are worked on at a time, a few more wait for a short while, and the rest are told at once that the assistant is busy. The gateway also limits each visitor.
- `ASSISTANT_ENABLED` is off unless somebody sets it.

## What is kept

- Nothing of a message: no database, no log, no trace (owner). When somebody then searches, the words of that search stand in the address, as with every search, so the gateway leaves them out of its traces. Only numbers are counted: how many messages, which topic, how long it took, how many failed.

## Consequences

- An answer that we did not write cannot be given. The list grows with what people really ask, but without reading messages we only see how often nothing fitted.
- Another model can be used by changing one file name. It has to pass the same list of test sentences first.
- The dialect is understood often, not always. We do not promise it until it is tested with more people.
