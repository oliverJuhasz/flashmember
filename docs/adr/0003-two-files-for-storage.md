# Keep data in two small files instead of a database

The core stores everything as text in two files: `library.json` holds what stays (lists, kits, items, settings) and `flashies.json` holds what goes away. The data is a few kilobytes and is always needed as a whole, so a database would add start-up time and a schema without giving anything back. Start-up time matters most, because speed is the product's main advantage.

## Consequences

- Android's backup is told to include `library.json` only, which is exactly the promise that flashies are never saved.
- Every change writes a whole file. That is fine for hundreds of items, not for many thousands.
- A field that is added later needs a default value, so that older files still open.
