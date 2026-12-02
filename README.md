# TripFair

An Android app that recommends places to visit and generates travel itineraries within a budget and a time limit, with fair cost splitting for group trips.

**Status:** early development

## Features

| Group | Functions |
| --- | --- |
| Authentication and account | Sign up · Email OTP verification · Sign in · Forgot password (email OTP) · Sign out · Edit profile |
| Trip setup | Create trip · Save draft · Invite members · Join trip · Set lodging · Set arrival and departure · Choose interests · Choose traveler type · Add companions |
| Travel needs | Describe needs · Set group conditions · Suggest places · Confirm suggestions · Edit or clear needs |
| Voting | Open voting · Set deadline · Vote · Submit ballot · Propose places · Comment · Request more suggestions · Rank results · Close voting · Reopen voting |
| Fixed events | Add event · Edit event · Delete event |
| Itinerary | Generate itinerary · Auto-schedule · View itinerary · View unscheduled places · Regenerate itinerary · Adjust daily hours · Adjust trip settings |
| Estimated costs | View cost per place · View cost breakdown · Select optional items · Calculate total · Compare with budget |
| Price contributions | Update price · Share price from expense log · Report incorrect price |
| Budget | Set budget · Choose suggested level · Choose shared or separate travel · Resolve over-budget |
| Expense log and settlement | Record expense · Choose split method · Enter or estimate transport cost · Choose settlement time · Calculate settlement · Mark as paid |
| Place discovery | Search places · Autocomplete · View place details · View reviews · Favorites · Search history |
| Utilities | Recognize a place from a photo · SOS location sharing · Manage emergency contacts |

## Tech stack

| Layer | Technologies |
| --- | --- |
| Android | Kotlin, Jetpack Compose, Navigation 3, Google Maps SDK, Retrofit/OkHttp, DataStore, Coil |
| Backend | NestJS, Prisma, JWT, Docker |
| Database | MySQL on Amazon RDS |
| Infrastructure | AWS EC2 (Docker, Caddy for HTTPS), Amazon RDS, Amazon ECR, AWS SSM Parameter Store, GitHub Actions |
| External APIs | Google Places API (New), Google Routes API, Google Cloud Vision API, Maps SDK for Android |
| Planned partners | Klook, GetYourGuide, Tiqets (tickets), Agoda (lodging); pending partner approval |

## Itinerary planning

Itinerary planning is modelled as a multi-day Team Orienteering Problem with Time Windows (TOPTW). Each day is one route that starts and ends at the lodging, and the whole group travels together.

- **Hard constraints:** the day's time window, opening hours, a 10-minute break between stops, each member's own budget (checked against the upper end of every price range), and required stops: places marked as must-visit, plus lunch and dinner. Lunch starts between 10:30 and 14:00 and dinner between 17:30 and 21:00; the planner picks the time inside each window.
- **Scores:** each member's vote gives a place +1 (want to go), 0 (neutral) or −1 (do not want).
- **Objective:** maximise the satisfaction of the least satisfied member, then the group's total satisfaction.
- **Algorithm:** Iterated Local Search (Vansteenwegen et al., 2009). The insert step adds the place with the best ratio of score to added time wherever the schedule stays feasible; money is a constraint, not part of the ratio. The shake step removes a few consecutive stops from each day and inserts again. The loop stops after several rounds without improvement or when the time limit is reached.
- **Travel time:** the planner estimates it from straight-line distance × 1.4 at 25 km/h; each planned day is then re-timed with one Google Routes request.

The evaluation compares plain greedy (the first insert pass), the full ILS and an exact brute-force solution on small instances, measuring total satisfaction, budget deviation, Jain's fairness index and runtime.
