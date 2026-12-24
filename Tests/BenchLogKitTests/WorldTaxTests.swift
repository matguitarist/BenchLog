import Foundation
import Testing
@testable import BenchLogKit

/// S-088 Europe, Asia and the Pacific: currencies, prices that include tax, whole units.
@Suite struct WorldTaxTests {
    let lines = [BillLine(kind: .labour, description: "Pose", hundredths: nil, unitCents: 10_000, amountCents: 10_000),
                 BillLine(kind: .part, description: "Écran", hundredths: 100, unitCents: 30_000, amountCents: 30_000)]

    func profile(_ country: Country) -> BusinessProfile {
        var profile = BusinessProfile()
        profile.setRegion(country, country.regions[0].code)
        return profile
    }

    @Test func everyCountryHasARegionACurrencyAndItsTaxes() {
        for country in Country.allCases {
            #expect(country.currencyCode.count == 3)
            #expect(!country.regions.isEmpty)
            #expect(Locale.commonISOCurrencyCodes.contains(country.currencyCode), "\(country)")
        }
        #expect(profile(.france).chargedTaxes == [TaxRate(.vat, rate: 200_000)])
        #expect(profile(.japan).chargedTaxes == [TaxRate(.consumption, rate: 100_000)])
        #expect(profile(.india).chargedTaxes.map(\.rate) == [90_000, 90_000])
        #expect(profile(.hongKong).chargedTaxes.isEmpty && profile(.malaysia).chargedTaxes.isEmpty)
    }

    @Test func aPriceWithTaxInItIsTheTotal() {
        let totals = Billing.totals(lines, discountCents: 4_000, for: profile(.france))
        #expect(totals.totalCents == 36_000)
        #expect(totals.subtotalCents == 30_000)
        #expect(totals.taxes == [TaxLine(kind: .vat, rate: 200_000, cents: 6_000)])
        #expect(totals.quotedCents == 36_000)
    }

    @Test func theFiguresAlwaysAddUp() {
        for country in Country.allCases {
            let unit = country.smallestUnit
            for amount in stride(from: 100, to: 100_000, by: 1_300) {
                let line = BillLine(kind: .part, description: "", hundredths: 100, unitCents: amount, amountCents: amount)
                let totals = Billing.totals([line], discountCents: 0, for: profile(country))
                #expect(totals.subtotalCents + totals.taxCents == totals.totalCents)
                #expect((totals.taxes.map(\.cents) + [totals.subtotalCents]).allSatisfy { $0 % unit == 0 && $0 >= 0 }, "\(country) \(amount)")
            }
        }
    }

    @Test func yenHaveNoCents() {
        let japan = profile(.japan)
        // 1 h 15 at ¥3,333 is ¥4,166.25
        let labour = LabourLine(repairId: UUID(), description: "", hundredthHours: 125, unitCents: 333_300)
        #expect(labour.amountCents(unit: japan.country.smallestUnit) == 416_600)
        let line = BillLine(kind: .part, description: "", hundredths: 100, unitCents: 100_000, amountCents: 100_000)
        let totals = Billing.totals([line], discountCents: 0, for: japan)
        #expect(totals.totalCents == 100_000 && totals.subtotalCents == 90_900 && totals.taxCents == 9_100)
        #expect(DocumentHTML(language: .english, country: .japan).money(150_000) == "¥1,500")
    }

    @Test func aBusinessNotRegisteredChargesNothing() throws {
        var profile = profile(.unitedKingdom)
        profile.taxes[0].number = "GB123456789"
        profile.chargesTaxes = false
        let totals = Billing.totals(lines, discountCents: 0, for: profile)
        #expect(totals.taxes.isEmpty && totals.subtotalCents == 40_000 && totals.totalCents == 40_000)
        #expect(profile.beforeTax(12_000) == 12_000)
        let html = try invoice(for: profile, in: .english)
        #expect(!html.contains("VAT") && html.contains("Subtotal") && !html.contains("including tax"))
    }

    @Test func movingBetweenCountriesSetsHowPricesWork() {
        var profile = profile(.germany)
        #expect(profile.pricesIncludeTax && profile.region == "")
        profile.chargesTaxes = false
        profile.setRegion(.canada, "QC")
        #expect(!profile.pricesIncludeTax && profile.chargesTaxes && profile.taxes.count == 2)
    }

    @Test func aProfileFromBeforeThisAddsTaxesOnTop() throws {
        let old = #"{"name":"Atelier","country":"CA","region":"ON","taxes":[{"kind":"hst","rate":130000,"number":""}]}"#
        let profile = try JSONDecoder().decode(BusinessProfile.self, from: Data(old.utf8))
        #expect(!profile.pricesIncludeTax && profile.chargesTaxes)
        #expect(Billing.totals(lines, discountCents: 0, for: profile).totalCents == 45_200)
    }

    @Test func documentsReadLikeTheCountrys() throws {
        var france = profile(.france)
        france.taxes[0].number = "FR12345678901"
        let french = try invoice(for: france, in: .french)
        for words in ["Total hors taxes", "TVA (20\u{00A0}%)", "Total taxes comprises", "N°\u{00A0}de TVA\u{00A0}:", "size: A4", "€"] {
            #expect(french.contains(words), "missing \(words)")
        }
        #expect(try invoice(for: profile(.unitedKingdom), in: .english).contains("£100.00"))
        #expect(try invoice(for: profile(.poland), in: .english).contains("zł"))
        var australia = profile(.australia)
        australia.taxes[0].number = "51 824 753 556"
        #expect(try invoice(for: australia, in: .english).contains("ABN: 51 824 753 556"))
        #expect(try invoice(for: BusinessProfile(), in: .french).contains("size: letter"))
    }

    @Test func aLimitAndAProfitCountTheTaxInThePrice() throws {
        let library = try Library()
        try library.save(profile(.france))
        let customer = try library.save(Customer(name: "Anne"))
        let device = try library.save(Device(customerId: customer.id, category: .phone, brand: "Apple", model: "iPhone"))
        let repair = try library.createRepair(deviceID: device.id, complaint: "Écran")
        try library.save(LabourLine(repairId: repair.id, description: "Pose", kind: .flat, unitCents: 12_000))
        try library.setApproval(.upTo, limitCents: 11_000, of: repair.id)
        #expect(try library.approvalState(of: repair.id) == .overLimit(subtotal: 12_000, limit: 11_000))

        let shop = try library.shop(named: "Atelier")
        let console = try library.save(Device(customerId: shop.id, category: .console, brand: "Sony", model: "PS4"))
        try library.setPurchase(5_000, of: console.id)
        try library.setDisposition(.sold, priceCents: 12_000, buyer: customer.id, of: console.id)
        #expect(try library.shopDevices().first?.profitCents == 5_000)   // 120 € is 100 € before VAT
    }

    @Test func aCreditNoteReversesATaxIncludedInvoice() throws {
        let (library, id) = try repair(for: profile(.france))
        let credit = try library.issueCreditNote(for: library.issue(.invoice, for: id).id)
        let totals = try #require(credit.document?.totals)
        #expect(totals.pricesIncludeTax && totals.totalCents == -10_000 && totals.subtotalCents == -8_333 && totals.taxCents == -1_667)
    }

    private func repair(for profile: BusinessProfile) throws -> (Library, UUID) {
        let library = try Library()
        try library.save(profile)
        let customer = try library.save(Customer(name: "Sam"))
        let device = try library.save(Device(customerId: customer.id, category: .phone, brand: "Apple", model: "iPhone"))
        let repair = try library.createRepair(deviceID: device.id, complaint: "Screen")
        try library.save(LabourLine(repairId: repair.id, description: "Screen", kind: .flat, unitCents: 10_000))
        return (library, repair.id)
    }

    private func invoice(for profile: BusinessProfile, in language: DocumentsLanguage) throws -> String {
        let (library, id) = try repair(for: profile)
        return DocumentHTML(language: language).document(try library.issue(.invoice, for: id))
    }
}
