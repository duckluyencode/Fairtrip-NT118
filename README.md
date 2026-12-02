# TripFair

An Android app that recommends places to visit and generates travel itineraries within a budget and a time limit, with fair cost splitting for group trips.

**Status:** early development

## Features

| Group | Functions |
| --- | --- |
| Authentication and account | Sign up · Email OTP verification · Sign in · Forgot password (email OTP) · Sign out · Edit profile · Change avatar |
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
| Android | Kotlin, Jetpack Compose, Google Maps SDK, Retrofit/OkHttp, Room, CameraX |
| Backend | NestJS, JWT, Docker |
| Database | MySQL on Amazon RDS |
| Infrastructure | AWS EC2, Amazon S3, GitHub Actions |
| External APIs | Google Places API (New), Google Cloud Vision API, GetYourGuide, Tiqets |

## Group itinerary planning

Group planning is a variant of the Team Orienteering Problem with per-member budget fairness, which is NP-hard. The planner chooses and orders places so that the trip fits the time limit, no member exceeds their own budget, and satisfaction is spread as evenly as possible. It works in three stages:

1. **Greedy construction** by value-to-cost ratio, with free places ranked first
2. **Local search** with 2-opt or simulated annealing
3. **Fairness check** that adjusts the plan so no member exceeds their budget

The evaluation compares plain greedy, the full pipeline and an exact ILP baseline (OR-Tools) on small instances, measuring total satisfaction, budget deviation, Jain's fairness index and runtime.
