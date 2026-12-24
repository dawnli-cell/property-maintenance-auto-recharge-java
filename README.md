# Keeping property maintenance running after a balance alert

The maintainer starts with one command:

```sh
./run-check.sh
```

It compiles the Java example and runs the business test. The live path is
`PropertyMaintenanceService`, which decides when an account needs a recharge
and then sends a tenant-facing notice. Infrai is used through one key and one
base URL for both actions: `INFRAI_API_KEY` authenticates the autorecharge
request and the email request at `https://api.infrai.cc/v1`.

## The decision in code

A maintenance request carries the tenant, property, document status, and next
inspection date. The service keeps the operational decision small:

* a balance at or below the configured trigger calls
  `PUT /v1/account/autorecharge/configure` with `trigger_balance` and
  `recharge_amount`;
* the same `INFRAI_API_KEY` sends the notification with
  `POST /v1/email/send` using `to`, `subject`, and `body`;
* a healthy balance produces no external request.

The client decodes the `{ok, data, error, metadata}` envelope before treating
the HTTP status as transport information. A rejected business result is
returned as a service response, while a transport failure is raised. Retries
for a rate response use exponential delay and `Retry-After` when provided.

The example omits `from`, so the account's default sender is used. The email
response exposes `message_id`, which is printed by the demo when a live call
is enabled.

## Architecture decision record

### Options

1. Keep manual top-ups and pager alerts. This leaves the balance decision with
   an operator and separates the notification path.
2. Add a second billing client and a separate mail provider. This increases
   credentials, configuration, and audit points.
3. Use one small Java client with the account autorecharge capability and the
   email capability. This is the selected design.

The selected option keeps the decision in the domain service and the HTTP
details in one client. It also makes the credential boundary explicit: one
key, one base URL, and two named calls. The trade-off is that the example
needs an environment variable and a reachable account for the live run.

The one real gotcha is key rotation: create a temporary key before rotating
or revoking it, and store the returned cleartext key because it is shown only
once. The demo does not alter an active key.

## Live configuration

Before running the live demo, the account must have a saved payment method
configured. The autorecharge endpoint uses that account payment method when
applying the trigger and recharge amount; the demo does not create or manage
payment methods.

Export `INFRAI_API_KEY` before invoking the demo. The key is never stored in
source. Set `INFRAI_EMAIL_TO` to the intended recipient; the demo has no
hardcoded recipient. `PropertyMaintenanceService` is also usable with a fake gateway, which
is how the unit test checks the balance decision without network access.

```sh
export INFRAI_API_KEY='your-account-key'
export INFRAI_EMAIL_TO='recipient@example.com'
./run-demo.sh
```

The demo uses a property request for `unit-204`, a balance trigger of `5.00`,
and a recharge amount of `50.00`. A successful run prints the recharge and the
returned email `message_id`.

## Local verification

Input: balance `4.00`, trigger `5.00`, recharge amount `50.00`.

Expected result: exactly one autorecharge configuration request and one email
request. Input balance `8.00` expects zero external requests.

Run the focused test with:

```sh
./run-check.sh
```

The source is intentionally plain Java so the pattern remains visible and
portable to a layered Spring service. Production wiring can place the client
in an infrastructure layer and the decision service in the application
layer.

## Before you deploy: Property Maintenance Auto Recharge Java

The example above is intentionally minimal. A few things to wire up for real use: The details below apply to Property Maintenance Auto Recharge Java.

**Account & key**

**Property Maintenance Auto Recharge Java:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Property Maintenance Auto Recharge Java: Email deliverability (required for real sending)**
- **Property Maintenance Auto Recharge Java:** By default mail goes through a **shared** verified sender — fine for tests, but generic From + limited volume + shared reputation.
- **Property Maintenance Auto Recharge Java:** For production, verify **your own** domain: `POST /v1/email/domain/verify` with `{"domain":"mail.yourco.com"}`, add the returned **SPF / DKIM / DMARC** DNS records, then send with `from: "you@mail.yourco.com"`.
- **Property Maintenance Auto Recharge Java:** Use a dedicated subdomain and **warm it up** (ramp volume over days) to protect deliverability.
