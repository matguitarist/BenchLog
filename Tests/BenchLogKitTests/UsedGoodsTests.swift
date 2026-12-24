import Foundation
import Testing
@testable import BenchLogKit

/// S-089 Parts and devices sold as used, billed without a tax once the law allows it.
@Suite struct UsedGoodsTests {
    let library: Library
    let customer: Customer

    init() throws {
        library = try Library()
        customer = try library.save(Customer(name: "Nadia Roy", documentsLanguage: .french))
    }

    /// Québec, with the QST off for used goods.
    var exempting: BusinessProfile {
        var profile = BusinessProfile()
        profile.setRegion(.canada, "QC")
        profile.taxes[1].exemptsUsed = true
        return profile
    }

    func line(_ cents: Int, _ condition: PartCondition?, kind: BillLine.Kind = .part) -> BillLine {
        BillLine(kind: kind, description: "", hundredths: 100, unitCents: cents, amountCents: cents, condition: condition)
    }

    @Test func usedGoodsAreTaxedUntilTheOwnerSaysOtherwise() {
        let totals = Billing.totals([line(10_000, .used)], discountCents: 0, for: BusinessProfile())
        #expect(totals.taxes.map(\.cents) == [500, 998] && totals.taxes.allSatisfy { $0.taxableCents == nil })
    }

    @Test func onlyTheExemptTaxLeavesUsedGoodsOut() {
        let lines = [line(5_000, nil, kind: .labour), line(10_000, .used), line(2_000, .new), line(3_000, .refurbished)]
        let totals = Billing.totals(lines, discountCents: 0, for: exempting)
        #expect(totals.taxes == [TaxLine(kind: .gst, rate: 50_000, cents: 1_000),
                                 TaxLine(kind: .qst, rate: 99_750, cents: 998, taxableCents: 10_000)])
        #expect(totals.subtotalCents == 20_000 && totals.totalCents == 21_998)
    }

    @Test func aDiscountIsSharedWithTheUsedGoods() {
        let totals = Billing.totals([line(10_000, .used), line(10_000, .new)], discountCents: 2_000, for: exempting)
        #expect(totals.taxes[1].taxableCents == 9_000 && totals.taxes[1].cents == 898 && totals.taxes[0].cents == 900)
    }

    @Test func pricesThatIncludeTaxStillAddUp() {
        var profile = exempting
        profile.pricesIncludeTax = true
        for amount in stride(from: 1, to: 30_000, by: 137) {
            let totals = Billing.totals([line(amount, .used), line(5_000, .new)], discountCents: 0, for: profile)
            #expect(totals.subtotalCents + totals.taxCents == totals.totalCents && totals.totalCents == amount + 5_000)
        }
        let used = Billing.totals([line(10_500, .used)], discountCents: 0, for: profile)
        #expect(used.subtotalCents == 10_000 && used.taxes.map(\.cents) == [500, 0])
        #expect(profile.beforeTax(10_500, condition: .used) == 10_000)
    }

    @Test func aRepairTakesTheConditionOfItsStockParts() throws {
        try library.save(exempting)
        let screen = try library.save(Part(name: "Écran", priceCents: 10_000, quantity: 1, condition: .used), fits: [])
        let device = try library.save(Device(customerId: customer.id, category: .phone, brand: "Apple", model: "iPhone"))
        let repair = try library.createRepair(deviceID: device.id, complaint: "Écran")
        try library.usePart(screen.id, on: repair.id)
        try library.useFreePart("Colle", on: repair.id, priceCents: 1_000)
        let invoice = try library.issue(.invoice, for: repair.id)
        #expect(invoice.document?.totals.taxes.map(\.cents) == [550, 100])
        let html = DocumentHTML(language: .french).document(invoice)
        #expect(html.contains("Écran (usagé)") && html.contains("%) sur 10,00") && !html.contains("Colle ("))
        let credit = try library.issueCreditNote(for: invoice.id)
        #expect(credit.document?.totals.taxes.last == TaxLine(kind: .qst, rate: 99_750, cents: -100, taxableCents: -1_000))
    }

    @Test func aShopDeviceIsSoldAsUsedUnlessToldOtherwise() throws {
        try library.save(exempting)
        let shop = try library.shop(named: "Atelier")
        let device = try library.save(Device(customerId: shop.id, category: .console, brand: "Sony", model: "PS4"))
        try library.setDisposition(.sold, priceCents: 10_000, buyer: customer.id, of: device.id)
        let first = try library.issueSaleInvoice(for: device.id)
        #expect(first.totalCents == 10_500)
        try library.issueCreditNote(for: first.id)
        #expect(try library.issueSaleInvoice(for: device.id, condition: .refurbished).totalCents == 11_498)
    }

    @Test func aCounterSaleMixesNewAndUsed() throws {
        try library.save(exempting)
        let totals = try library.counterSaleTotals([CounterSaleItem(description: "Manette", unitCents: 4_000, condition: .used),
                                                    CounterSaleItem(description: "Câble", unitCents: 1_000, condition: .new)])
        #expect(totals.taxes.map(\.cents) == [250, 100])
    }

    @Test func theChoiceIsKeptButNotAcrossProvinces() throws {
        var profile = try JSONDecoder().decode(BusinessProfile.self, from: JSONEncoder().encode(exempting))
        profile.useStandardTaxes()
        #expect(profile.taxes.map(\.exemptsUsed) == [false, true])
        profile.setRegion(.canada, "MB")
        profile.setRegion(.canada, "QC")
        #expect(profile.taxes.allSatisfy { !$0.exemptsUsed })
        let old = #"{"country":"CA","region":"QC","taxes":[{"kind":"qst","rate":99750,"number":"1"}]}"#
        #expect(try JSONDecoder().decode(BusinessProfile.self, from: Data(old.utf8)).taxes == [TaxRate(.qst, rate: 99_750, number: "1")])
    }
}
