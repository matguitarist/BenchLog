import Foundation

/// Where the business is: it decides the taxes, their names, and the currency.
public enum Country: String, Codable, CaseIterable, Sendable, Identifiable {
    case canada = "CA", unitedStates = "US"
    // Europe
    case austria = "AT", belgium = "BE", bulgaria = "BG", croatia = "HR", cyprus = "CY", czechia = "CZ", denmark = "DK",
         estonia = "EE", finland = "FI", france = "FR", germany = "DE", greece = "GR", hungary = "HU", iceland = "IS",
         ireland = "IE", italy = "IT", latvia = "LV", lithuania = "LT", luxembourg = "LU", malta = "MT", netherlands = "NL",
         norway = "NO", poland = "PL", portugal = "PT", romania = "RO", slovakia = "SK", slovenia = "SI", spain = "ES",
         sweden = "SE", switzerland = "CH", turkey = "TR", unitedKingdom = "GB"
    // Asia and the Pacific
    case australia = "AU", china = "CN", hongKong = "HK", india = "IN", indonesia = "ID", japan = "JP", malaysia = "MY",
         newZealand = "NZ", philippines = "PH", singapore = "SG", southKorea = "KR", taiwan = "TW", thailand = "TH", vietnam = "VN"
    public var id: String { rawValue }

    public var currencyCode: String {
        switch self {
        case .canada: "CAD"
        case .unitedStates: "USD"
        case .austria, .belgium, .bulgaria, .croatia, .cyprus, .estonia, .finland, .france, .germany, .greece, .ireland, .italy,
             .latvia, .lithuania, .luxembourg, .malta, .netherlands, .portugal, .slovakia, .slovenia, .spain: "EUR"
        case .czechia: "CZK"
        case .denmark: "DKK"
        case .hungary: "HUF"
        case .iceland: "ISK"
        case .norway: "NOK"
        case .poland: "PLN"
        case .romania: "RON"
        case .sweden: "SEK"
        case .switzerland: "CHF"
        case .turkey: "TRY"
        case .unitedKingdom: "GBP"
        case .australia: "AUD"
        case .china: "CNY"
        case .hongKong: "HKD"
        case .india: "INR"
        case .indonesia: "IDR"
        case .japan: "JPY"
        case .malaysia: "MYR"
        case .newZealand: "NZD"
        case .philippines: "PHP"
        case .singapore: "SGD"
        case .southKorea: "KRW"
        case .taiwan: "TWD"
        case .thailand: "THB"
        case .vietnam: "VND"
        }
    }

    /// True where bills are in whole units: yen, won, forints… Amounts are still stored in
    /// hundredths, so 1500 yen is 150 000, and every amount is a multiple of `smallestUnit`.
    public var usesWholeUnits: Bool { ["HUF", "IDR", "ISK", "JPY", "KRW", "TWD", "VND"].contains(currencyCode) }

    /// The smallest amount billed, in hundredths.
    public var smallestUnit: Int { usesWholeUnits ? 100 : 1 }

    /// Provinces and territories, or states and DC, by code. Elsewhere, one region with no
    /// code: the whole country.
    public var regions: [TaxRegion] {
        switch self {
        case .canada: TaxRegion.provinces
        case .unitedStates: TaxRegion.states
        default: [TaxRegion(country: self, code: "", name: rawValue, taxes: standardTaxes)]
        }
    }

    /// The country's standard rate, where it has one for all of it. Checked in December 2026.
    private var standardTaxes: [TaxRate] {
        func vat(_ rate: Int) -> [TaxRate] { [TaxRate(.vat, rate: rate)] }
        func gst(_ rate: Int) -> [TaxRate] { [TaxRate(.gst, rate: rate)] }
        return switch self {
        case .canada, .unitedStates, .hongKong: []
        case .switzerland: vat(81_000)
        case .luxembourg: vat(170_000)
        case .malta: vat(180_000)
        case .cyprus, .germany: vat(190_000)
        case .austria, .bulgaria, .france, .turkey, .unitedKingdom: vat(200_000)
        case .belgium, .czechia, .latvia, .lithuania, .netherlands, .romania, .spain: vat(210_000)
        case .italy, .slovenia: vat(220_000)
        case .ireland, .poland, .portugal, .slovakia: vat(230_000)
        case .estonia, .greece, .iceland: vat(240_000)
        case .croatia, .denmark, .norway, .sweden: vat(250_000)
        case .finland: vat(255_000)
        case .hungary: vat(270_000)
        case .australia: gst(100_000)
        case .newZealand: gst(150_000)
        case .singapore: gst(90_000)
        case .japan: [TaxRate(.consumption, rate: 100_000)]
        // Half goes to the state, half to the centre.
        case .india: [TaxRate(.cgst, rate: 90_000), TaxRate(.sgst, rate: 90_000)]
        // The law says 12 %, on eleven twelfths of the price.
        case .indonesia: vat(110_000)
        case .china: vat(130_000)
        case .philippines: vat(120_000)
        case .southKorea, .vietnam: vat(100_000)
        case .taiwan: vat(50_000)
        case .thailand: vat(70_000)
        // Parts and labour are taxed differently: the shop enters its own rate.
        case .malaysia: [TaxRate(.sst, rate: 0)]
        }
    }

    /// Prices are shown to customers with the tax in them nearly everywhere but North America.
    public var pricesUsuallyIncludeTax: Bool { self != .canada && self != .unitedStates && self != .hongKong }

    /// Letter paper in North America and the Philippines, A4 elsewhere.
    public var paper: CGSize {
        [.canada, .unitedStates, .philippines].contains(self) ? PageLayout.letter : PageLayout.a4
    }

    /// Countries where new customers' documents start in French (Canada goes by province).
    var speaksFrench: Bool { [.france, .belgium, .luxembourg, .switzerland].contains(self) }

    /// "€1,234.56" in the given locale: the currency's own sign, and whole units where it has no cents.
    public func currencyFormat(_ locale: Locale = .autoupdatingCurrent) -> Decimal.FormatStyle.Currency {
        // The short sign of every dollar is "$", a franc has none, and a leu's is "L" in French.
        let isAmbiguous = currencyCode.hasSuffix("D") && currencyCode != "VND" || ["CHF", "RON"].contains(currencyCode)
        let style = Decimal.FormatStyle.Currency(code: currencyCode, locale: locale).presentation(isAmbiguous ? .standard : .narrow)
        return usesWholeUnits ? style.precision(.fractionLength(0)) : style
    }
}

/// A kind of sales tax. Each prints under its own name in the document's language.
public enum TaxKind: String, Codable, CaseIterable, Sendable {
    case gst, hst, qst, pst, rst, sales, vat, consumption, cgst, sgst, sst

    public func name(_ language: DocumentsLanguage) -> String {
        switch (self, language) {
        case (.gst, .french): "TPS"
        case (.gst, .english): "GST"
        case (.hst, .french): "TVH"
        case (.hst, .english): "HST"
        case (.qst, .french): "TVQ"
        case (.qst, .english): "QST"
        case (.pst, .french): "TVP"
        case (.pst, .english): "PST"
        case (.rst, .french): "TVD"
        case (.rst, .english): "RST"
        case (.sales, .french): "Taxe de vente"
        case (.sales, .english): "Sales tax"
        case (.vat, .french): "TVA"
        case (.vat, .english): "VAT"
        case (.consumption, .french): "Taxe de consommation"
        case (.consumption, .english): "Consumption tax"
        case (.cgst, _): "CGST"
        case (.sgst, _): "SGST"
        case (.sst, _): "SST"
        }
    }

    /// India's two halves share one number, asked for once.
    public var hasOwnNumber: Bool { self != .sgst }

    /// The label before the business's registration number.
    public func numberLabel(_ language: DocumentsLanguage, in country: Country = .canada) -> String {
        switch (self, language) {
        case (.gst, _) where country == .australia: "ABN"
        case (.cgst, _), (.sgst, _): "GSTIN"
        case (.consumption, .french): "N° d’enregistrement"
        case (.consumption, .english): "Registration No."
        case (.sales, .french): "N° de permis de vente"
        case (.sales, .english): "Seller's Permit No."
        case (_, .french): "N° de \(name(.french))"
        case (_, .english): "\(name(.english)) No."
        }
    }
}

/// One tax the business charges: its kind, its rate in millionths (5 % = 50 000), and
/// the business's registration number for it.
public struct TaxRate: Codable, Hashable, Sendable {
    public var kind: TaxKind
    public var rate: Int
    public var number: String
    /// True where the law lets a shop sell used goods without this tax. Off until the owner
    /// says so: Québec announced it for the QST in December 2026, with no date yet.
    public var exemptsUsed: Bool

    public init(_ kind: TaxKind, rate: Int, number: String = "", exemptsUsed: Bool = false) {
        self.kind = kind
        self.rate = rate
        self.number = number
        self.exemptsUsed = exemptsUsed
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        kind = try c.decode(TaxKind.self, forKey: .kind)
        rate = try c.decode(Int.self, forKey: .rate)
        number = try c.decode(String.self, forKey: .number)
        // Profiles and documents from before used goods have no such key.
        exemptsUsed = try c.decodeIfPresent(Bool.self, forKey: .exemptsUsed) ?? false
    }

    /// Whether goods in this condition are sold without the tax. Refurbished goods, and those
    /// with no condition, are taxed like new ones.
    public func exempts(_ condition: PartCondition?) -> Bool { exemptsUsed && condition == .used }
}

/// A province, territory, or state, and the taxes a repair shop there charges by default.
/// The rates are the standard ones known when this was written: Settings lets people
/// change any rate, and US local rates are always theirs to enter.
public struct TaxRegion: Hashable, Sendable, Identifiable {
    public var country: Country
    public var code: String
    /// The English name; the app shows it translated.
    public var name: String
    public var taxes: [TaxRate]
    public var id: String { "\(country.rawValue)-\(code)" }

    public static func find(_ country: Country, _ code: String) -> TaxRegion? {
        country.regions.first { $0.code == code }
    }

    private static let gst = TaxRate(.gst, rate: 50_000)

    public static let provinces: [TaxRegion] = [
        TaxRegion(country: .canada, code: "AB", name: "Alberta", taxes: [gst]),
        TaxRegion(country: .canada, code: "BC", name: "British Columbia", taxes: [gst, TaxRate(.pst, rate: 70_000)]),
        TaxRegion(country: .canada, code: "MB", name: "Manitoba", taxes: [gst, TaxRate(.rst, rate: 70_000)]),
        TaxRegion(country: .canada, code: "NB", name: "New Brunswick", taxes: [TaxRate(.hst, rate: 150_000)]),
        TaxRegion(country: .canada, code: "NL", name: "Newfoundland and Labrador", taxes: [TaxRate(.hst, rate: 150_000)]),
        TaxRegion(country: .canada, code: "NS", name: "Nova Scotia", taxes: [TaxRate(.hst, rate: 140_000)]),
        TaxRegion(country: .canada, code: "NT", name: "Northwest Territories", taxes: [gst]),
        TaxRegion(country: .canada, code: "NU", name: "Nunavut", taxes: [gst]),
        TaxRegion(country: .canada, code: "ON", name: "Ontario", taxes: [TaxRate(.hst, rate: 130_000)]),
        TaxRegion(country: .canada, code: "PE", name: "Prince Edward Island", taxes: [TaxRate(.hst, rate: 150_000)]),
        TaxRegion(country: .canada, code: "QC", name: "Quebec", taxes: [gst, TaxRate(.qst, rate: 99_750)]),
        TaxRegion(country: .canada, code: "SK", name: "Saskatchewan", taxes: [gst, TaxRate(.pst, rate: 60_000)]),
        TaxRegion(country: .canada, code: "YT", name: "Yukon", taxes: [gst]),
    ]

    /// State sales tax base rates in millionths; counties and cities add their own.
    private static let stateRates: [(String, String, Int)] = [
        ("AL", "Alabama", 40_000), ("AK", "Alaska", 0), ("AZ", "Arizona", 56_000), ("AR", "Arkansas", 65_000),
        ("CA", "California", 72_500), ("CO", "Colorado", 29_000), ("CT", "Connecticut", 63_500), ("DE", "Delaware", 0),
        ("DC", "District of Columbia", 60_000), ("FL", "Florida", 60_000), ("GA", "Georgia", 40_000), ("HI", "Hawaii", 40_000),
        ("ID", "Idaho", 60_000), ("IL", "Illinois", 62_500), ("IN", "Indiana", 70_000), ("IA", "Iowa", 60_000),
        ("KS", "Kansas", 65_000), ("KY", "Kentucky", 60_000), ("LA", "Louisiana", 50_000), ("ME", "Maine", 55_000),
        ("MD", "Maryland", 60_000), ("MA", "Massachusetts", 62_500), ("MI", "Michigan", 60_000), ("MN", "Minnesota", 68_750),
        ("MS", "Mississippi", 70_000), ("MO", "Missouri", 42_250), ("MT", "Montana", 0), ("NE", "Nebraska", 55_000),
        ("NV", "Nevada", 68_500), ("NH", "New Hampshire", 0), ("NJ", "New Jersey", 66_250), ("NM", "New Mexico", 48_750),
        ("NY", "New York", 40_000), ("NC", "North Carolina", 47_500), ("ND", "North Dakota", 50_000), ("OH", "Ohio", 57_500),
        ("OK", "Oklahoma", 45_000), ("OR", "Oregon", 0), ("PA", "Pennsylvania", 60_000), ("RI", "Rhode Island", 70_000),
        ("SC", "South Carolina", 60_000), ("SD", "South Dakota", 42_000), ("TN", "Tennessee", 70_000), ("TX", "Texas", 62_500),
        ("UT", "Utah", 61_000), ("VT", "Vermont", 60_000), ("VA", "Virginia", 53_000), ("WA", "Washington", 65_000),
        ("WV", "West Virginia", 60_000), ("WI", "Wisconsin", 50_000), ("WY", "Wyoming", 40_000),
    ]

    public static let states: [TaxRegion] = stateRates.map { code, name, rate in
        TaxRegion(country: .unitedStates, code: code, name: name, taxes: rate == 0 ? [] : [TaxRate(.sales, rate: rate)])
    }
}

extension BusinessProfile {
    /// The region's standard taxes, keeping the registration numbers already entered and
    /// whether used goods are exempt.
    public mutating func useStandardTaxes() {
        let numbers = Dictionary(taxes.map { ($0.kind, $0.number) }, uniquingKeysWith: { a, _ in a })
        let exempting = Set(taxes.filter(\.exemptsUsed).map(\.kind))
        taxes = (TaxRegion.find(country, region)?.taxes ?? []).map { tax in
            var tax = tax
            tax.number = numbers[tax.kind] ?? ""
            tax.exemptsUsed = exempting.contains(tax.kind)
            return tax
        }
    }

    /// Moves the business to another country or region with its standard taxes.
    public mutating func setRegion(_ country: Country, _ code: String) {
        // A local rate belongs to one place; whether labour is taxed, to one country.
        // So does an exemption for used goods.
        if country != self.country || code != region {
            localRate = 0
            for i in taxes.indices { taxes[i].exemptsUsed = false }
        }
        if country != self.country {
            taxesLabour = true
            chargesTaxes = true
            pricesIncludeTax = country.pricesUsuallyIncludeTax
        }
        self.country = country
        region = code
        useStandardTaxes()
    }

    /// The rate each tax is charged at: a US sales tax adds the local rate. None for a
    /// business that is not registered for tax.
    public var chargedTaxes: [TaxRate] {
        guard chargesTaxes else { return [] }
        var charged = taxes.filter { $0.rate > 0 }
        if country == .unitedStates, localRate > 0 {
            if let i = charged.firstIndex(where: { $0.kind == .sales }) {
                charged[i].rate += localRate
            } else {
                charged.append(TaxRate(.sales, rate: localRate))
            }
        }
        return charged
    }

    /// The language a new customer's documents start in.
    public var defaultDocumentsLanguage: DocumentsLanguage {
        country == .canada && region == "QC" || country.speaksFrench ? .french : .english
    }

    /// What is left of a price once the taxes in it are taken out; the price itself where
    /// taxes are added on top.
    public func beforeTax(_ cents: Int, condition: PartCondition? = nil) -> Int {
        guard pricesIncludeTax else { return cents }
        let rate = chargedTaxes.filter { !$0.exempts(condition) }.reduce(0) { $0 + $1.rate }
        return Billing.roundHalfUp(cents * 1_000_000, 1_000_000 + rate, unit: country.smallestUnit)
    }
}
