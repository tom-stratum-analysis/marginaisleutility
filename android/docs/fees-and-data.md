# Fee, shipping, and data research

Research checked December 8, 2026 for the United States and USD. Marketplace rules change, seller accounts differ, and the in-app overrides take precedence when a seller’s current account shows different costs.

## eBay

Source reviewed: eBay Seller Center, **Seller fees**, plus eBay’s official API deprecation status and Browse API overview.

- Casual sellers receive 250 zero-insertion-fee listings per month in most categories; additional listings are generally $0.35. The default model assumes no incremental insertion fee.
- The individual-seller preset for most categories is 13.6% up to $7,500 and 2.35% above that portion.
- Books/movies/music use a 15.3% preset with the same modeled upper portion.
- Consumer electronics use a 9% preset with the same modeled upper portion.
- The per-order fee is $0.30 for orders of $10 or less and $0.40 for orders above $10.
- Final value fees are based on the total sale amount, including item price, shipping, and applicable buyer sales tax. The app makes buyer tax configurable because the amount varies.
- Store subscriptions, seller-performance surcharges, promoted listings, optional upgrades, international fees, sneakers, vehicles, and special category rules require overrides or are outside this version.

Data access: Browse API supports active listing searches by keyword and GTIN with an application access token. eBay’s Finding API was decommissioned in February 2025. Current official sold-data access through Marketplace Insights is restricted, so this public demonstration uses a user-configured third-party sold-listings provider instead. Sold requests ask that provider for accepted Best Offer prices; when returned, the accepted amount takes precedence over the original listing price. Explicitly non-USD rows are excluded.

## Amazon

Sources reviewed: Amazon’s **Selling on Amazon fee schedule (United States)**, selling-plan pricing, **Update to U.S. Referral and Fulfillment by Amazon fees for 2026**, current SP-API connection guidance, Catalog Items API, and Product Pricing API.

- The Individual plan preset deducts $0.99 per item sold. The Professional plan is represented by disabling that per-item deduction; users can allocate subscription cost through Other costs if desired.
- Referral fees vary by category and price band. The general preset is 15%; consumer electronics use 8%; clothing uses 5%, 10%, or 17% at its modeled price thresholds. Most non-media categories apply a $0.30 minimum referral fee.
- The media preset adds a $1.80 closing-fee allowance.
- Referral fees use item price plus shipping or gift wrap charged to the buyer, excluding marketplace-collected sales tax.
- FBM deducts the configured shipping estimate and packaging.
- FBA estimates the size tier from all three packaged dimensions and weight. Shipping weight compares dimensional weight using a 139 divisor where applicable.
- The FBA planning model includes price-band small-standard rates, large-standard rates, bulky/extra-large formulas, seasonal storage by cubic volume, an inbound/prep allowance, and the 3.5% fuel and logistics surcharge effective April 17, 2026. During the holiday peak window it adds a fulfillment buffer.
- Apparel, dangerous goods, small-bulky items, low-inventory charges, aged stock, returns processing, placement choices, and other account-specific charges can differ. An ASIN-specific FBA override is available. Users should confirm the exact estimate in Amazon Revenue Calculator before buying.

Data access: Catalog Items searches by UPC, EAN, ASIN, seller SKU (with seller ID), or keywords. Product Pricing retrieves current offers, with summary/lowest-price parsing as a fallback when the offers array is empty. These operations do not provide completed-sale history; this absence is treated as a serious evidence limitation rather than replaced with invented sales. Explicitly non-USD offers are excluded.

## Mercari

Source reviewed: Mercari Help, **Fees on Mercari**, updated October 23, 2026, including shipping rates effective October 19, 2026.

- Listing is free.
- The seller fee preset is 10% of item price plus buyer-paid shipping.
- No separate seller payment-processing fee is added under the current structure.
- Buyer Protection is a buyer-paid charge and is not deducted from seller proceeds.
- Standard direct deposit has no cash-out fee; optional Instant Pay and failed deposits are not automatically allocated per sale.
- Prepaid-label estimates use published USPS Ground Advantage and FedEx Economy rates. The estimator uses actual versus dimensional weight and selects the lower modeled label among available rows.
- Packages no larger than one cubic foot with longest side no greater than 22 inches use the published Best-rate rows; larger packages use Standard-rate rows.
- Actual carrier charges can vary with destination, measured dimensions/weight, overages, packaging, eligibility, and seller choices. Manual shipping overrides are available.
- Media Mail, trading-card envelopes, optional authentication, cancellation penalties, and seller-tier discounts are not automatic defaults.

Data access: Mercari does not offer a broadly documented, self-service public developer API for general US active/sold listing research. The app requires a user-supplied third-party provider key and identifies that source in the result. Active rows use the provider’s current-price field, sold rows use sold-price fields, and explicitly non-USD rows are excluded.

## Uncertainty and ratings

Marketplace base errors default to 8% for eBay, 12% for Amazon, and 10% for Mercari. These are editable planning assumptions, not marketplace-published error rates.

The app adds uncertainty for:

- No sold comps: 15 percentage points and rating capped at Low.
- One or two sold comps: 10 points.
- Three to five sold comps: 6 points.
- Six to ten sold comps: 3 points.
- Interquartile price dispersion: up to 20 points.
- Median sold age above 30 or 60 days: 3 or 6 points.
- Missing sold dates: 2 points.

Total item-price uncertainty is capped at 60%. The app also applies separate shipping stress in the conservative scenario. These heuristics make weak evidence visible; they do not turn a small sample into a reliable forecast.

Default High requires at least $25 expected net and 30% ROI. Default Medium requires at least $10 expected net and 15% ROI. Other positive outcomes are Low; zero or negative expected net is Unprofitable. A positive result whose conservative scenario loses money is downgraded to at most Low.

## Known limits

- Automated results can mix models, variants, bundles, conditions, or accessories. Users must inspect source listings.
- A store SKU is often retailer-specific and may not map to marketplace listings; product keywords are recommended.
- A QR code can contain arbitrary content. The app places it in the editable identifier field for user review.
- Current offers do not prove sales velocity or future sale price.
- No advertising, tax, return, or storage allowance can predict every account’s actual expense.
- No result is a guarantee of sale, demand, account eligibility, or profit.
