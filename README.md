# MngStore-Ref-Invoice-Generator

Installable Android reference application created to evaluate invoice-management ideas for the Galata project.

## Important source note

The upstream repository `sampurnv/invoice-generator-android` documents a complete Kotlin/Room invoice application, but the public `main` tree inspected on 2026-08-27 contains the database/repository layer while several documented UI/PDF/project-support files are absent. A raw clone therefore is not sufficient for a reproducible APK build.

This repository is a clean-room runnable reference rebuild based on the documented workflow and data model rather than a verbatim copy of missing upstream files.

## Included in this runnable reference

- 100% offline SQLite storage
- Customer list and customer creation
- Product/service catalogue and sale prices
- Multiple line items per invoice
- Quantity × unit-price calculation
- Invoice total
- Invoice history
- Invoice detail with price snapshots
- Seed data so the app can be explored immediately after installation
- GitHub Actions APK build

## Why it matters for Galata

The useful architectural lesson is the separation of:

1. `customers`
2. `items`
3. `invoices` (header)
4. `invoice_items` (individual lines)

This is safer than storing a comma-separated product list in a single factor record and makes quantities, historical prices, reporting and later customer ledgers much easier to implement.

## APK

GitHub Actions builds an artifact named `MngStore-Ref-Invoice-Generator-v1.0.apk` from the `release` variant. It uses the Android debug signing key only so the reference APK can be installed for evaluation; it is not a production Play Store signing configuration.

Build automation is enabled on the `main` branch.

## Build locally

Requirements: JDK 17, Android SDK 35 and Gradle 8.7.

```bash
gradle :app:assembleRelease
```

## Attribution

Upstream reference: `sampurnv/invoice-generator-android`.
The upstream README describes the project as MIT licensed. This rebuild does not copy missing upstream implementation files; source code in this repository was written specifically for this reference build.
