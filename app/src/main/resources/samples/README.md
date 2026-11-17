# Sample listing photos

These five pictures ship inside the application. On a fresh database `SeedData` copies one of them
onto each seeded listing (first photo slot), so the cards, the review queue and the listing details
have a picture to show without anyone uploading one by hand.

Each file was taken from Wikimedia Commons, scaled so that its longer edge is 1280 px, and
re-encoded as JPEG; that resize is the only change made. Nothing here is a product photo of the
actual item the demo listing describes — they are freely licensed pictures of the same kind of
object.

| File | Seeded listing | Source | Author | Licence |
|---|---|---|---|---|
| `textbook.jpg` | L101 Calculus Textbook (Stewart) | [College Textbooks.jpg](https://commons.wikimedia.org/wiki/File:College_Textbooks.jpg) | Inayaysad | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0) |
| `charger.jpg` | L102 MacBook Pro Charger 61W | [Notebook-Computer-AC-Adapter.jpg](https://commons.wikimedia.org/wiki/File:Notebook-Computer-AC-Adapter.jpg) | Evan-Amos | Public domain |
| `lamp.jpg` | L103 IKEA Desk Lamp | [A desk lamp.jpg](https://commons.wikimedia.org/wiki/File:A_desk_lamp.jpg) | AirbusA330772673 | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0) |
| `calculator.jpg` | L104 Graphing Calculator TI-84 | [TI-84 Plus front.jpg](https://commons.wikimedia.org/wiki/File:TI-84_Plus_front.jpg) | Kevauto | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0) |
| `fridge.jpg` | L105 Mini Fridge | [Haier Mini Refridgerator.JPG](https://commons.wikimedia.org/wiki/File:Haier_Mini_Refridgerator.JPG) | BrittanyJ | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0) |

The four share-alike files stay under the same licence in this resized form. Attribution above is
what that licence asks for, so keep this table with the files.

Copies of these pictures are written to `app/data/photos/<listingId>/0.jpg` when the database is
seeded; that directory is excluded from git. See `app/README.md` for where photos live and how to
reset them.
