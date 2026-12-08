# FlipSignal

FlipSignal is a standalone Android retail-arbitrage research app for US sellers using USD. Scan or enter an SKU, UPC/EAN, barcode, QR content, or ASIN; enter the store price and final packaged dimensions; then retrieve live marketplace evidence and compare expected profit on eBay, Amazon, and Mercari.

The app contains **no demonstration listings and no embedded credentials**. A live data source must be configured on each phone before an analysis can succeed.

## What it does

- Camera scanning for common barcodes and QR codes, plus manual identifier and keyword entry.
- Parallel live lookups:
  - eBay active listings through the official Browse API.
  - eBay completed sales through a user-configured CompSniper-compatible provider.
  - Amazon catalog items and current offers through the official Selling Partner API.
  - Mercari active and sold listings through the configured third-party provider.
- Active and sold evidence together, with sold listings prioritized. No completed-sale evidence is shown as a serious red flag and caps a positive result at Low.
- High, Medium, Low, and Unprofitable ratings using configurable net-profit and ROI thresholds.
- Tappable results with sale-price range, conservative/expected/optimistic outcomes, itemized costs, break-even price, and source-listing links.
- Dimensional weight, item dimensions, scale weight, marketplace fees, purchase tax, buyer-paid shipping, packaging, advertising, returns allowance, Amazon FBM/FBA costs, and manual overrides.
- Marketplace-specific uncertainty based on a configurable base rate, sold-sample count, price dispersion, and sale recency.
- Encrypted on-device storage for credentials and endpoints using Android Keystore. The last analysis is stored only in app-private storage.
- Settings changes recalculate the last retrieved listings without consuming another provider request.

## Android requirements

- Android 8.0 or later.
- Camera for scanning; manual entry remains available without a camera.
- Internet access for live provider requests.
- Android Studio with an Android 35 SDK for source builds.

## Provider setup in the app

Open **Settings** and enter values obtained from each provider’s current official documentation. Provider endpoints are intentionally not committed; paste the appropriate HTTPS base URLs into the app at setup time.

### eBay active listings

1. Create an eBay Developers Program application and production keyset.
2. Enter its client ID, client secret, and production API base URL.
3. The app obtains an application access token with the client-credentials grant and searches the US marketplace.

### eBay sold listings and Mercari

1. Create an account with a compatible sold-listings data provider.
2. Enter the provider API key and API base URL.
3. Review that provider’s pricing, request quota, data quality, and terms. These are third-party services, not marketplace-owned APIs.

Mercari does not provide a general self-service public developer API for this use case. FlipSignal therefore uses the configured third-party adapter and does not embed scraping, cookies, or a user’s Mercari login.

### Amazon

1. Register and authorize a Selling Partner API application with access to Catalog Items and Product Pricing operations.
2. Enter the LWA client ID, LWA client secret, seller refresh token, LWA base URL, and North America SP-API base URL.
3. Seller ID is optional. With a seller ID and no product keywords, a non-UPC/EAN/ASIN identifier is looked up as your seller SKU; otherwise, enter useful product keywords for catalog search.
4. No AWS access keys are requested. Current SP-API calls use LWA access tokens. If no individual offers are returned, the adapter checks the response’s documented summary/lowest-price entries.

Amazon’s selected operations provide current offers but not completed-sale history. Amazon ratings therefore always display a demand-confidence warning and positive results are capped at Low.

## Build and install

Open the project in Android Studio, allow the standard Gradle dependencies to resolve, and run the app on a phone. Alternatively, use the included Gradle wrapper to run the unit tests and assemble the debug APK:

```sh
./gradlew testDebugUnitTest assembleDebug
```

Android Studio displays the run destination and handles installation. For a distributable release, generate your own signing configuration locally; never commit a keystore or signing password.

The supplied debug build is for evaluation only. It contains no provider values, but debug builds are not a substitute for a properly signed production release.

## Profit model

Expected item price uses the trimmed sold median when available. If active listings also exist, the estimate blends 75% sold median with 25% active median. With no sold evidence, the active median is used and the rating is capped.

Net profit subtracts marketplace fees, per-order or selling-plan charges, shipping or FBA fulfillment, storage and inbound allowances, packaging, acquisition cost and purchase tax, returns/loss allowance, advertising allowance, and configured other costs. Buyer sales tax is not treated as seller revenue; eBay’s applicable fee-base treatment is modeled separately.

The conservative scenario lowers item price by the full uncertainty amount and increases shipping by 20%. The optimistic scenario moves price upward by 65% of the uncertainty amount and reduces shipping by 10%. These are planning scenarios, not statistical guarantees.

See the research notes for effective dates, sources, and limitations.

## Public-repository hygiene

- No passwords, API keys, tokens, secrets, personal identities, local paths, private addresses, provider hostnames, signing material, or environment-specific values are committed.
- All provider values are entered at runtime and kept on the running phone.
- Local SDK configuration, build outputs, keystores, and APKs are excluded from version control.
- The repository includes the complete buildable source, setup workflow, tests, and editable assumptions.
- Do not add real credentials to issue reports, screenshots, logs, or support requests.

## License

See the repository root `LICENSE.md`. Third-party libraries retain their respective licenses.
