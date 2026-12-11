# [3.2.0](https://github.com/gravitee-io/gravitee-json-validation/compare/3.1.0...3.2.0) (2026-12-11)


### Features

* stop a pattern match that runs longer than one second ([#52](https://github.com/gravitee-io/gravitee-json-validation/issues/52)) ([9d714e8](https://github.com/gravitee-io/gravitee-json-validation/commit/9d714e850560d3155b747a86d6cc765dc3e03435))

# [3.1.0](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.5...3.1.0) (2026-11-23)


### Features

* add the uniqueItemProperties keyword ([250550f](https://github.com/gravitee-io/gravitee-json-validation/commit/250550f8ce20250deaae93d49c47a90f3c5ab7f9))

## [3.0.5](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.4...3.0.5) (2026-11-10)


### Bug Fixes

* inject defaults of optional properties and of the matching oneOf branch ([00f9d66](https://github.com/gravitee-io/gravitee-json-validation/commit/00f9d667b583adbaad730cdec9b70e067a66029b))
* keep branch defaults when another oneOf is satisfied by several branches ([a530753](https://github.com/gravitee-io/gravitee-json-validation/commit/a53075330e48d3c63993e0a2c2b15d40f9beb064))

## [3.0.4](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.3...3.0.4) (2026-10-29)


### Bug Fixes

* accept JSON Schema 2019-09 and 2020-12 dialects ([c1f0cbb](https://github.com/gravitee-io/gravitee-json-validation/commit/c1f0cbbf53788b62fabb22189947c7533bf186b9))

## [3.0.3](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.2...3.0.3) (2026-10-05)


### Bug Fixes

* keep legacy oneOf choices when the discriminator is absent ([196e399](https://github.com/gravitee-io/gravitee-json-validation/commit/196e3999b3349c02eaf688343b3a0e6e71a541be))
* select oneOf branch by discriminator and re-validate corrected config ([d03b7c6](https://github.com/gravitee-io/gravitee-json-validation/commit/d03b7c68d944cfaddbacdb7b31f4e3344fc0470d))

## [3.0.2](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.1...3.0.2) (2026-06-15)


### Bug Fixes

* skip non-required defaults when schema declares required array ([94f2c5b](https://github.com/gravitee-io/gravitee-json-validation/commit/94f2c5b06c5e195a63e95c995d19d399000eff37))
* support legacy draft 4 "id" keyword on draft 7 dialect ([f3a4b3f](https://github.com/gravitee-io/gravitee-json-validation/commit/f3a4b3fdc5c5eb4e75d9aa66c7ad00b1db71a503))

## [3.0.1](https://github.com/gravitee-io/gravitee-json-validation/compare/3.0.0...3.0.1) (2026-06-07)


### Bug Fixes

* **deps:** update dependency com.github.ben-manes.caffeine:caffeine to v3.2.4 ([52c2a1a](https://github.com/gravitee-io/gravitee-json-validation/commit/52c2a1a33504a04891cc69da8996dd64a765f9c7))

# [3.0.0](https://github.com/gravitee-io/gravitee-json-validation/compare/2.3.0...3.0.0) (2026-06-07)


### chore

* **deps:** bump gravitee-parent version to 24.0.2 ([873debf](https://github.com/gravitee-io/gravitee-json-validation/commit/873debf416447ba057d332f4a8884dbb0ed2aed0))


### Features

* migrate from everit-json-schema to networknt/json-schema-validator ([d4f8d6a](https://github.com/gravitee-io/gravitee-json-validation/commit/d4f8d6a0913cbd31ac6bd9cc970798d46dbc5edf))


### BREAKING CHANGES

* **deps:** requires Java21

# [2.3.0](https://github.com/gravitee-io/gravitee-json-validation/compare/2.2.0...2.3.0) (2026-03-24)


### Features

* improve violation tolerance to use root default values for oneOf ([#33](https://github.com/gravitee-io/gravitee-json-validation/issues/33)) ([e9cd1f5](https://github.com/gravitee-io/gravitee-json-validation/commit/e9cd1f52b191bcbddc12132f0e24a69d6c3638d8))

# [2.2.0](https://github.com/gravitee-io/gravitee-json-validation/compare/2.1.0...2.2.0) (2026-02-13)


### Features

* improve violation tolerance to update default values ([3d41e93](https://github.com/gravitee-io/gravitee-json-validation/commit/3d41e93f07afe040986e7a920d4cb6dc252514c4))

# [2.1.0](https://github.com/gravitee-io/gravitee-json-validation/compare/2.0.2...2.1.0) (2025-11-21)


### Features

* add caching for compiled schemas to improve performance ([cc0847b](https://github.com/gravitee-io/gravitee-json-validation/commit/cc0847bf9eac04f0286c48645828e2896ca7c765))

## [2.0.2](https://github.com/gravitee-io/gravitee-json-validation/compare/2.0.1...2.0.2) (2025-11-07)


### Bug Fixes

* use pointer instead of schema location ([67743da](https://github.com/gravitee-io/gravitee-json-validation/commit/67743dab9fcdc77e2c5dda079f6a492d329c63eb))

## [2.0.1](https://github.com/gravitee-io/gravitee-json-validation/compare/2.0.0...2.0.1) (2023-11-22)


### Bug Fixes

* **deps:** update dependency org.json:json to v20231013 ([791dbb8](https://github.com/gravitee-io/gravitee-json-validation/commit/791dbb8c7fba09286cd53448974948e97148c694))

# [2.0.0](https://github.com/gravitee-io/gravitee-json-validation/compare/1.0.0...2.0.0) (2023-08-31)


### chore

* **deps:** update gravitee-parent ([7aa3608](https://github.com/gravitee-io/gravitee-json-validation/commit/7aa3608b097ee636ba76e5e586665e8a37e3749c))


### BREAKING CHANGES

* **deps:** require Java17

# 1.0.0 (2023-04-20)


### Features

* implement json validation service ([68854e1](https://github.com/gravitee-io/gravitee-json-validation/commit/68854e1bfc0c70c1fb77261800a6415500c5d199))
