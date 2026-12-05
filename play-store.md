# Play Store — listing and form answers

Everything to paste into Play Console for QuickGames (`com.greenopal.quickgames`). The listing text and
graphics are in `app/android/src/main/play/`, in the layout the gradle-play-publisher plugin reads, so
they can be uploaded automatically later.

## Links

| Field | Value |
|---|---|
| Privacy policy | https://quickgame-336e4.web.app/privacy |
| Account deletion URL | https://quickgame-336e4.web.app/privacy#delete |
| Contact email | handyandroidapps@gmail.com |

## Store listing (Grow → Store presence → Main store listing)

| Field | Source |
|---|---|
| App name (30 max) | `listings/en-US/title.txt` |
| Short description (80 max) | `listings/en-US/short-description.txt` |
| Full description (4000 max) | `listings/en-US/full-description.txt` |
| App icon 512×512 | `listings/en-US/graphics/icon/icon.png` |
| Feature graphic 1024×500 | `listings/en-US/graphics/feature-graphic/feature.png` |
| Phone screenshots | `listings/en-US/graphics/phone-screenshots/*.png` |

Store settings: category **Game → Strategy**, contact email as above, no website needed.

## App content (Policy → App content)

**Privacy policy:** the URL above.

**App access:** All functionality is available without special access. Sign-in is anonymous and automatic.

**Ads:** No, the app does not contain ads.

**Content rating** (IARC questionnaire): category **Game**.

| Question | Answer |
|---|---|
| Violence | Yes: fantasy or sci-fi combat between small pixel-art characters (Squad soldiers, Mini RPG monsters). No blood, gore or realistic violence against humans |
| Fear / horror | No |
| Sexuality, nudity | No |
| Language (profanity, crude humour) | No |
| Controlled substances (drugs, alcohol, tobacco) | No |
| Gambling, simulated gambling | No. Rock Paper Scissors has no stakes, money or prizes |
| Users can interact or exchange content | Yes: players see each other's chosen display names. There is no chat and no free-text messaging |
| Shares the user's location with others | No |
| Digital goods purchases | No |
| Unrestricted web access | No |

Expected result: around PEGI 7 / ESRB Everyone 10+. Accept whatever IARC gives.

**Target audience and content:** ages **13 and over** (13–15, 16–17, 18+). Not designed for children; the store
listing doesn't target them.

**Data safety:**

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | Yes |
| Is all collected data encrypted in transit? | Yes |
| Which account creation methods does your app support? | Anonymous / no username-password. If asked for a deletion URL, use the one above |
| Can users request that their data be deleted? | Yes (by email, see the deletion URL) |

Data types, all **Collected: yes, Shared: no, Processed ephemerally: no, Purpose: App functionality only**:

| Category → type | What it is | Required? |
|---|---|---|
| Personal info → Name | The display name (nickname) the player chooses | Required |
| Personal info → User IDs | The anonymous Firebase account ID | Required |
| App activity → Other user-generated content | Game moves and results | Required |
| Device or other IDs → Device or other IDs | The push notification (FCM) token | Required (collected automatically) |

Not collected: location, email, phone, contacts, photos, files, financial info, health, messages, audio, calendar,
web history, app info and performance (no crash reporting or analytics yet; update this if Crashlytics or
Analytics are added).

**Other declarations:** Government app: no. Financial features: none. Health: no. News app: no.

## Testers

Testing → Internal testing → Testers: create an email list with your testers' Google account emails,
save, and send them the **opt-in link** shown on that page.
