# 🩸 Blood Bank Manager

**DSA Project #62 — Section 3L**
**Student:** Raj Narayan Singh  |  **ERP:** RU-25-11093
**Required concepts:** Hash Table · Linked List · Binary Search · Sorting

A console application that manages blood donors and blood stock the way a real blood bank would:
registering donors, enforcing donation rules, storing bags in expiry order, issuing the safest
compatible blood to patients, and finding nearby donors in an emergency.

> **Every core data structure is implemented from scratch** – no `HashMap`, `LinkedList`,
> `Collections.sort` or `Arrays.binarySearch` is used for the project logic.

---

## Features

| Feature | How it works |
|---|---|
| Donor registry | Custom hash table, `donorId → Donor`, O(1) average lookup |
| Donation eligibility | Age 18-65, weight ≥ 45 kg, 90-day gap between donations |
| Stock storage | One sorted linked list per blood group, ordered by expiry date |
| **FEFO issuing** | *First-Expiry-First-Out* – the bag closest to expiry leaves first, so less blood is wasted |
| **Smart compatibility** | Real ABO/Rh rules. Exact group first, then compatible groups from least to most versatile, so universal donor **O-** is spent last |
| Expiry management | Bags last 35 days; expired bags are purged automatically and can never be issued |
| Emergency donor search | Donors sorted by city (merge sort); a city is found with two binary searches (`lowerBound` / `upperBound`) |
| Expiry window report | "Which bags expire in the next N days?" – merge sort + binary search on dates |
| Low-stock alerts | Highlights groups below the threshold |
| Persistence | Auto-saves to `data/donors.csv` and `data/units.csv` (atomic write via temp file) |
| Audit log | Every register / donate / issue / purge action is logged in a linked list |
| Tests + CI | 15 dependency-free tests, GitHub Actions workflow included |

## Data structures and complexity

| Structure | Where it is used | Complexity |
|---|---|---|
| `CustomHashTable` (separate chaining, djb2 hash, power-of-two capacity, resize at load 0.75) | Donor registry; inventory (`BloodGroup → list`) | put / get / remove: **O(1)** average |
| `SinglyLinkedList` (tail pointer, stable `insertSorted`, `removeIf`) | Stock per group (sorted by expiry); audit log | issue (`removeFirst`): **O(1)**; add bag: O(k) for k bags of that group |
| `Sorting.mergeSort` (stable) | City index, expiry reports, top donors | **O(n log n)** |
| `BinarySearch.lowerBound/upperBound` | City lookup, expiry-window lookup | **O(log n + m)** for m matches |

The city index is cached and rebuilt only after a new registration, so repeated searches cost
only the binary search.

## Project structure

```
src/main/java/bloodbank/
├── Main.java                  console menu
├── Demo.java                  scripted walkthrough (--demo)
├── ds/                        CustomHashTable, SinglyLinkedList, Sorting, BinarySearch
├── model/                     BloodGroup (compatibility rules), Donor, BloodUnit
├── service/                   BloodBankService (business logic), IssueResult, BloodBankException
└── storage/                   CsvStore
src/test/java/bloodbank/TestRunner.java
```

## How to run

Requires **JDK 17+**.

```bash
# Linux / macOS
./run.sh            # interactive menu
./run.sh --demo     # scripted demo with sample data
./run.sh test       # run all tests

# Windows
run.bat
run.bat --demo
run.bat test
```

Manual build:

```bash
mkdir out
javac -d out $(find src -name '*.java')
java -cp out bloodbank.Main
```

## Sample demo output

```
--- 4. A+ patient needs 2 units (only 1 A+ in stock -> compatible group used, universal O- is spared) ---
  issued U00003  A+   donor=D0003  collected=2026-12-19 expires=2027-01-23
  issued U00002  O+   donor=D0002  collected=2026-12-19 expires=2027-01-23
  shortfall = 0

--- 6. Binary search: eligible Raipur donors compatible with an AB- patient ---
  D0006  Priya Nair             A-   Raipur       9000000006  donations=0
  D0008  Sana Ali               B-   Raipur       9000000008  donations=0
```

## Possible extensions

GUI / REST API with Spring Boot, database storage, SMS alerts to donors, multiple blood components
(plasma, platelets), multi-branch inventory transfer.
