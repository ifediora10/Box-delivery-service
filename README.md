# Box Delivery Service

A REST service for dispatching boxes loaded with small items. Built with **Java 17** and
**Spring Boot 3**, using Spring Data JPA over an in-memory **H2** database.

---

## Build, run, test

Requires **JDK 17+** and **Maven 3.9+**. Nothing else — the database is in-memory, so there is
no server to install or configure.

```bash
# build and run the tests
mvn clean verify

# run the service
mvn spring-boot:run
```

The API starts on <http://localhost:8080>.

```bash
# run only the tests
mvn test

# or build a jar and run it directly
mvn clean package
java -jar target/box-delivery-service-1.0.0.jar
```

Useful once it's running:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- H2 console: <http://localhost:8080/h2-console> — JDBC URL `jdbc:h2:mem:boxdb`, user `sa`, no password

A fleet of **10 boxes** and **6 items** is preloaded on every start from
`src/main/resources/data.sql`.

---

## API

All endpoints accept and return JSON. Base path: `/api/v1/boxes`.

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/boxes` | Create a box |
| `POST` | `/api/v1/boxes/{txref}/items` | Load a box with items |
| `GET` | `/api/v1/boxes/{txref}/items` | Items currently loaded on a box |
| `GET` | `/api/v1/boxes/available` | Boxes that can accept items right now |
| `GET` | `/api/v1/boxes/{txref}/battery` | Battery level for a box |
| `GET` | `/api/v1/boxes` | The whole fleet |
| `PATCH` | `/api/v1/boxes/{txref}/state` | Advance a box through its delivery lifecycle |

The last two aren't in the brief. `GET /boxes` makes the service easy to inspect, and the state
endpoint exists because otherwise four of the six states would be unreachable.

### Try it

```bash
# Boxes that can be loaded right now
curl http://localhost:8080/api/v1/boxes/available

# Create a box
curl -X POST http://localhost:8080/api/v1/boxes \
  -H 'Content-Type: application/json' \
  -d '{"txref":"BOX-0011","weightLimit":450,"batteryCapacity":85}'

# Load it
curl -X POST http://localhost:8080/api/v1/boxes/BOX-0011/items \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"name":"Camera_Module","weight":200,"code":"CAM_010"},
               {"name":"Spare-Cable","weight":50,"code":"CBL_02"}]}'

# Check what's on board, and the battery
curl http://localhost:8080/api/v1/boxes/BOX-0011/items
curl http://localhost:8080/api/v1/boxes/BOX-0011/battery

# Send it out
curl -X PATCH http://localhost:8080/api/v1/boxes/BOX-0011/state \
  -H 'Content-Type: application/json' -d '{"state":"DELIVERING"}'
```

The two functional rules, demonstrated against the preloaded fleet:

```bash
# BOX-0007 sits at 10% battery -> 409
curl -i -X POST http://localhost:8080/api/v1/boxes/BOX-0007/items \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"name":"Anything","weight":10,"code":"ANY_1"}]}'

# BOX-0003 has a 300g limit with 170g already on board -> 409
curl -i -X POST http://localhost:8080/api/v1/boxes/BOX-0003/items \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"name":"Too_Heavy","weight":200,"code":"HEAVY_1"}]}'
```

`requests.http` in the project root has the same walkthrough in a form you can click through in
IntelliJ or the VS Code REST Client.

### Errors

One consistent shape for every failure:

```json
{
  "timestamp": "2026-08-12T09:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Load of 200g exceeds the remaining capacity of box 'BOX-0003' (limit 300g, already loaded 170g, free 130g)",
  "path": "/api/v1/boxes/BOX-0003/items"
}
```

| Status | When |
|---|---|
| `400` | Validation failed — response includes a `fieldErrors` map |
| `404` | No box with that txref |
| `409` | Duplicate txref, weight limit exceeded, battery too low, or wrong state for loading |

---

## Assumptions

The brief invited assumptions, so here they are.

**Weights are whole grams.** An `int` throughout. Grams are the natural unit for a 500g limit and
there's no need for fractional precision.

**`txref` is the public identifier.** Every endpoint addresses boxes by `txref` rather than the
database id, since that's the reference a client would already hold. It's unique and capped at 20
characters. The numeric primary key stays internal.

**Loading a batch is all-or-nothing.** If the request contains five items and the third would
overflow the box, nothing is loaded. Partially applying a request would leave the caller unsure
what actually happened.

**A box can be loaded incrementally.** Items can be added across several calls while the box is
`IDLE` or `LOADING`. A box only accepts items in those two states — once it's `LOADED`,
`DELIVERING`, `DELIVERED` or `RETURNING` it's out of circulation until it comes back to `IDLE`.

**Loading sets the state automatically.** The first successful load moves a box from `IDLE` to
`LOADING`. When it reaches its exact weight limit it becomes `LOADED`, since there is nothing more
it can take.

**"Available for loading" means genuinely loadable**: `IDLE` or `LOADING`, at least 25% battery,
**and** some capacity left. A full box is technically idle but useless to a client asking what it
can load next, so it's excluded.

**The 25% battery rule is enforced on any path into `LOADING`** — loading items, creating a box
directly in `LOADING`, or a manual state change. The rule is about the state, not one endpoint.

**Returning a box to `IDLE` unloads it.** That's what makes a box reusable for the next dispatch;
otherwise items would accumulate forever.

**Item codes are not unique.** Two boxes may each carry an item coded `MED_001` — the code
describes what the item *is*, not which physical unit it is. Adding a uniqueness constraint would
prevent shipping two of the same thing.

**Battery is stored, not measured.** Actually talking to hardware is out of scope per the brief,
so the percentage is a field the fleet would keep updated.

**H2 rather than MySQL**, so `mvn spring-boot:run` works on a clean machine with no setup. Only
the `spring.datasource` block in `application.yml` would change to point at a real server.

### What I left out on purpose

No authentication, no pagination, and no audit history. None are required here, and each would
add surface area without demonstrating anything the brief asks about. A production version would
want all three, plus optimistic locking on the box row if concurrent loading were a real concern.

---

## Layout

```
src/main/java/com/assessment/boxdelivery
├── model/          Box, Item, BoxState. Box owns the weight/battery/availability rules.
├── repository/     Spring Data JPA repository
├── service/        BoxService — the use cases and rule enforcement
├── web/            Controller, request/response records, one exception handler
└── exception/      NotFound / Duplicate / BusinessRule
```

Business rules live on the `Box` entity where they belong — `remainingCapacity()`,
`hasEnoughBatteryToLoad()`, `isAvailableForLoading()` — so the service reads as orchestration
rather than a pile of conditionals, and the rules can be unit tested without Spring.

---

## Tests

```bash
mvn test
```

- **`BoxServiceTest`** — the rules in isolation with Mockito: weight limit (including capacity
  already used), the 25% battery floor, loading a box that's mid-delivery, duplicate txrefs,
  automatic `LOADING`/`LOADED` transitions, and that a rejected load persists nothing.
- **`BoxApiIntegrationTest`** — full HTTP round trips against the preloaded data, covering the
  happy path plus the 400/404/409 responses.
