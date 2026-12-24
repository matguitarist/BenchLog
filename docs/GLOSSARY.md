# BenchLog glossary

One name per idea, in the app UI (English). Document terms (French) are in the second table.

## Things

| Term | Means | Not |
| --- | --- | --- |
| Customer | A person who brings in devices | client, contact |
| Owner | Who a device belongs to: a customer, or the shop (Propriétaire) | client (for a shop device) |
| Shop | The business itself as an owner; one record, named after the business, never listed as a customer (Atelier) | stock, inventory, me |
| Internal job | A repair on a device the shop owns; no intake slip, estimate, or invoice, its last status reads Done (Interne) | own repair, refurb |
| In Stock / For Sale / Kept / Sold | What became of a shop device (En stock, À vendre, Gardé, Vendu) | listed, archived |
| Cost | For a shop device: what the shop paid, plus parts at cost on its internal jobs (Coût) | expense, spend |
| Profit / Loss | Sale price − cost, once sold (Profit, Perte) | margin, gain |
| Device | One physical unit owned by a customer, identified by serial or IMEI | item, unit, product, console |
| Category | The kind of device: Computer, Phone, Tablet, Console, Handheld, Other | type, class |
| Brand | The maker: Nintendo, Apple, Dell | manufacturer, make |
| Model | The product line: Switch, iPhone 13, XPS 15 | console, product |
| Revision | A hardware variant of a model: OLED Model, HAC-001, A2633 | version, variant, edition |
| Catalog | The tree of Category → Brand → Model → Revision | database, list, library |
| Repair | One job on one device, from check-in to pickup | ticket, project, job, work order |
| Ticket Number | The repair's number, shown as #0042 | ID, job number, RMA |
| Warranty Repair | A repair opened as the warranty of an earlier repair of the same device: "Warranty of #0042" (Réparation sous garantie, Garantie de) | RMA, return, redo, comeback |
| Status | Where a repair is: Intake … Picked Up | state, stage, phase |
| Complaint | What the customer says is wrong | problem, issue, symptom |
| Diagnosis | What the technician found | finding, cause |
| Note | A timestamped line of text on a customer, device, or repair | comment, log entry, memo |
| Timeline | The notes and status changes on a repair, in time order | history, log, activity |
| Passcode | The device's unlock code or pattern | password, PIN, unlock code |
| Photo | An image attachment | picture, image |
| File | A non-image attachment (PDF, boardview, …) | document, attachment |
| Board | A boardview file opened in BenchLog's Board window: the board's parts, pins, and nets, top or bottom (Carte) | boardview viewer, PCB view |
| Schematic | The circuit diagram PDF shown beside a board; BenchLog finds the selected part or net in it (Schéma) | guide, manual |
| Net | A connection on a board: every pin wired to it, like PPBUS_G3H (Réseau) | signal, trace, rail |
| Part Info | A board part's type, value and ratings from the schematic, its pages, and its pins with their nets (Infos sur la pièce, ⌘I) | inspector, details, properties |
| Explain This Part | Asks Claude what a board part does, from its schematic page; the answer is kept with the schematic (Expliquer cette pièce) | AI, assistant, analyze |
| Reading | A meter reading on a board's pin or net (diode mode, voltage, resistance, or OL), kept on the repair (Mesure) | measurement, probe, value |
| Part | A component kept in stock or ordered for a repair | component, item, SKU |
| Kind | What a part is: Part, Accessory, Cable, Controller, Game, Supply (Type : Pièce, Accessoire, Câble, Manette, Jeu, Fourniture) | type, category, class |
| Condition (part) | The state a part is sold in: New, Used, Refurbished (Neuf, Usagé, Remis à neuf) | state, grade |
| Location | Where a part sits in the shop: a shelf, a bin, a drawer (Emplacement) | bin, place, storage |
| Price | What a customer pays for one part (Prix); Cost is what the shop paid | selling price, vending price, retail |
| Margin | A part's price less its cost, with the share of the price (Marge) | profit, markup |
| Barcode | The UPC or EAN printed on a part's box (Code-barres); the SKU is the shop's or vendor's own code | UPC field, scan code |
| Add by Barcode | Scan boxes to put them in the inventory, one unit per scan; a new barcode is looked up online and reviewed before it becomes a part (Ajouter par code-barres) | scan, import, quick add |
| Starter Parts | The usual parts, accessories, cables, and controllers of a console, added at zero stock with a suggested price (Pièces de départ) | template, preset, sample parts |
| Catalog | The brands, models, and revisions the device fields suggest (Catalogue) | list, database |
| Merge Into | Rename a catalog name to one that exists, so the two become one | combine, join |
| Inventory | The parts kept in stock (Parts tab) | In stock, stock list |
| Low Stock | A part at or below its low-stock threshold | out of stock, running low |
| Fits | The catalog models a part works with (Compatible avec) | compatible, supports |
| Needed / Ordered / Received / Installed | Where a part for a repair is (Requise, Commandée, Reçue, Installée) | missing, pending, used |
| To Order / Incoming | Parts Needed / Ordered across open repairs (À commander, En route) | backorder, shipping |
| Guide | A repair manual: a PDF or a Markdown note, linked to what it covers | manual, doc, schematic |
| Covers | The categories, brands, models, or revisions a guide is for (Couvre) | links to, fits, applies to |
| Overview | A model's main guide (`_index.md` in a vault), listed first (Vue d’ensemble) | index, home |
| General | A guide that covers nothing in the catalog (Général) | misc, uncategorized |
| Import Guides | Add a folder of guides at once, after checking what each covers | sync, bulk add |
| Open in Window | Show a guide in its own window, beside a repair | pop out, detach |
| Library | BenchLog's folder of data and files on disk | vault, database, store |
| Backup | One `.benchlog` file with the whole library (Sauvegarde) | export, archive, snapshot |
| Restore | Replace the library with a backup (Restaurer) | import, load, revert |
| Labour | Work billed on a repair, by the hour or at a flat price (Main-d’œuvre) | service, time, work line |
| Discount | An amount taken off before taxes (Rabais) | rebate, coupon |
| Estimate | A priced document the customer approves or refuses before work (Estimation) | quote, quotation |
| Invoice | A numbered, frozen bill (Facture, F-0001); its number never changes | bill, receipt |
| Intake Slip | The paper the customer signs at check-in (Bon de dépôt) | receipt, ticket, work order |
| Paid / Unpaid | Whether an invoice is settled, and how: Cash, Debit, Credit, e-Transfer (Payée / Impayée) | settled, open |
| Approval rule | What the customer allows at check-in: Go ahead, Ask for an estimate first, or Go ahead up to an amount, before taxes or tax included as prices are (Approbation) | authorization, consent, limit |
| To Collect | A Ready repair with no paid invoice yet (À encaisser) | owing, due, outstanding |
| Business | Settings → Business: the details printed on every document (Entreprise) | company, shop, profile |
| Country | Where the business is; it sets the currency, the taxes, the paper, and whether prices include tax (Pays) | market, locale |
| Region | The province, territory, or state the business is in, in Canada and the US; it sets the taxes | location, jurisdiction |
| Tax | One tax charged on a bill: GST, HST, QST, PST, RST, a US sales tax, VAT (TVA), Consumption tax, CGST, SGST, or SST, each with a rate and a registration number | levy, duty |
| Prices include tax | The prices typed are what the customer pays, and the taxes are taken out of the total (Prix taxes comprises) | gross, TTC, inclusive |
| Used goods | Parts and devices sold as Used; a tax can be turned off for them (Biens usagés) | second-hand, pre-owned |
| Charge tax | Off for a business not registered for tax: nothing is charged or printed (Facturer les taxes) | exempt, tax-free |
| Total before tax / Total including tax | The first and last lines of a total where prices include tax (Total hors taxes / Total taxes comprises) | net, gross |
| Local rate | US only: the county and city rate added to the state's sales tax | city tax |
| Tax labour | Whether labour is taxed; off in states that tax only parts | taxable services |
| Credit Note | A numbered document (NC-0001) that cancels an invoice by reversing its lines and taxes; « Note de crédit » | refund invoice, void, credit memo |
| Stock History | Every change to a part's stock, newest first, with why (installed, received, counted, damaged, sold…) and the ticket or invoice | log, ledger, movements |
| Count | Set a part's stock to what is on the shelf; the difference is recorded | recount, audit, stocktake |
| Restock | An order of stock for the shelf from one vendor: Draft, Ordered, Received | purchase order, PO, supplier order |
| Counter Sale | Parts or items sold without a repair, invoiced to a customer or a walk-in | retail sale, POS, quick sale |
| Walk-in | A buyer with no customer record; the invoice prints "Walk-in customer" | anonymous, guest, cash customer |
| Stock value / Inventory at cost | Parts on the shelf × their cost, plus shop devices in stock or for sale at what they cost | asset value, valuation |
| Server | The BenchLog server on the shop network that holds the shared library | cloud, backend, host |
| Sync / Sync Now | Send this device's changes to the server and get the others' | upload, refresh, backup |
| This Mac as the Server | The server built into BenchLog, run on this Mac as a login item from Settings > Sync; « Ce Mac comme serveur » | host, local server, server mode |
| Start / Stop / Restart Server | Stop Server pauses the server on this Mac, and every device stays connected; « Démarrer / Arrêter / Redémarrer le serveur ». Stop Using This Mac as the Server turns it off for good | quit, kill, disable, pause sharing |
| Token | The secret the server prints on its first start; every device needs it to connect | password, API key |
| Library Key | The secret that seals passcodes before they reach the server, shown as a recovery code; another device needs it to join | password, encryption key, PIN |
| Connect / Replace This Mac's Library | Link this library to the server; when the server holds another library, back this one up and take the server's | join, merge, link |
| Refund | Paying a credit note back to the customer, with the method; « Remboursement » | reimbursement, payback |
| Invoice Sale | Invoice a sold shop device to its buyer, with taxes; « Facturer la vente » | bill of sale, receipt |
| Reports | The sidebar page with what was invoiced and the tax collected in a month, quarter, or year (Rapports) | analytics, accounting |
| Dashboard | The first sidebar page: the open repairs, the ones that need attention, the parts to deal with, and the month's sales (Tableau de bord) | home, overview, summary |
| Needs Attention | Open repairs that ask for something: Overdue, Promised Today, To Collect, Awaiting Approval, or over 14 days on the bench (À surveiller) | alerts, to do, urgent |
| Overdue | An open repair, not Ready, whose promised date has passed (En retard) | late, past due |
| Collected / Owed | Invoices paid less credit notes refunded / invoices neither paid nor credited (Encaissé / À recevoir) | revenue, receivables |

## Statuses (in order)

| Status | Means |
| --- | --- |
| Intake | Checked in, not looked at yet |
| Diagnosing | Being diagnosed |
| Awaiting Approval | Estimate sent, waiting on the customer |
| Waiting on Parts | Blocked by a part that is Needed or Ordered |
| In Progress | Being repaired |
| Ready | Done, waiting for pickup |
| Picked Up | Returned to the customer (closed) |
| Cancelled | Closed without repair |

## Actions

| Term | Means | Not |
| --- | --- | --- |
| New Repair | Open a repair for a device (⌘N) | check in, create ticket, add job |
| New Customer | Add a customer (⌘⇧N) | create client, add contact |
| Add Device | Add a device to a customer | register, new unit |
| Add Note | Add a note to the timeline (⌘⇧K) | comment, log |
| Show Passcode / Hide Passcode | Reveal or mask the passcode | unlock, view |
| Move to Trash | Soft delete with what goes with it (a customer's devices and repairs); Edit > Undo brings it back (⌘⌫); « Placer dans la corbeille » | delete, remove, archive |
| Empty Trash | Delete for good what has been in the Trash over 30 days, with its files (Settings → Backup); « Vider la corbeille » | purge, clean up |
| Add Labour | Add a labour line at the hourly rate | add service, add time |
| Add Photo or File | Copy photos or files into the record shown (⇧⌘P) | attach, upload, import |
| Print Intake Slip | Make the intake slip PDF and open it (⌘P) | print receipt |
| Print Estimate | Issue an estimate PDF and open it | send quote |
| Invoice | Issue the next numbered invoice (⇧⌘I); « Facturer » | bill, create invoice |
| Search BenchLog | Find any customer, phone, device, serial, ticket, note, part, or guide (⌘F); « Rechercher dans BenchLog » | global search, quick open, spotlight |
| Find in Guide | Find text inside the guide in front (⌘F there) | search guide |
| BenchLog Help | The Help window (⌘?): one topic per job, in the app's language; « Aide BenchLog » | manual, docs, FAQ |
| Report a Problem | Open a new GitHub issue with the version filled in; « Signaler un problème » | feedback, bug report, contact us |
| Approve / Refuse | Record the customer's answer to an estimate | accept, decline |

## Document terms (fr-CA, printed)

| UI term | On documents |
| --- | --- |
| Intake slip | Bon de dépôt |
| Estimate | Estimation |
| Invoice | Facture |
| Complaint | Description du problème |
| Ticket Number | N° de dossier |
| Subtotal | Sous-total |
| GST / QST | TPS / TVQ |
| HST / PST / RST | TVH / TVP / TVD |
| Sales tax (US) | Taxe de vente |
| VAT / Consumption tax | TVA / Taxe de consommation |
| Total before tax / Total including tax | Total hors taxes / Total taxes comprises |
| Taxable amount (parts) | Montant taxable (pièces) |
| Paid | Payé |
| Credit Note / Refunded | Note de crédit / Remboursé |
| Stock History | Historique du stock |
| Count (the shelf) | Compter |
| Remove Damaged | Retirer endommagées |
| Opening stock | Stock initial |
| Restock (order) | Réappro (commande de réapprovisionnement) |
| Order More / Add Low Parts | Commander plus / Ajouter les pièces en stock bas |
| Mark Ordered / Receive | Marquer commandée / Recevoir |
| Counter Sale / Walk-in | Vente au comptoir / Client de passage |
| Stock value / Inventory at cost | Valeur du stock / Inventaire au coût |
| Server / Sync / Token | Serveur / Synchro / Jeton |
| Connect / Disconnect | Connecter / Déconnecter |
| Library Key | Clé de bibliothèque |
