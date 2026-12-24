import BenchLogKit
import SwiftUI

extension TaxRegion {
    /// The province's or state's name in the app's language.
    var title: String { String(localized: String.LocalizationValue(name)) }
}

extension Country {
    var title: String { Locale.current.localizedString(forRegionCode: rawValue) ?? rawValue }
    static var byTitle: [Country] { allCases.sorted { $0.title.localizedStandardCompare($1.title) == .orderedAscending } }
    var regionTitle: String {
        self == .canada ? String(localized: "Province or territory") : String(localized: "State")
    }
}

/// Settings → Business → Taxes: where the business is, and each tax it charges with its
/// rate and registration number. Picking a place fills in its standard taxes.
struct TaxSection: View {
    @Binding var profile: BusinessProfile
    @State private var pricesAreInAnotherCurrency = false

    var body: some View {
        Section {
            Picker("Country", selection: Binding(get: { profile.country }, set: { country in
                guard country != profile.country else { return }
                profile.setRegion(country, country == .canada ? "QC" : country.regions[0].code)
                pricesAreInAnotherCurrency = country.currencyCode != Money.currencyCode
            })) {
                ForEach(Country.byTitle) { Text($0.title).tag($0) }
            }
            if pricesAreInAnotherCurrency {
                Label("Prices already entered keep their numbers, now in \(currencyName). Check your hourly rate and parts.", systemImage: "exclamationmark.triangle")
                    .font(.callout)
                    .foregroundStyle(.orange)
            }
            if profile.country.regions.count > 1 {
                Picker(profile.country.regionTitle, selection: Binding(get: { profile.region }, set: { profile.setRegion(profile.country, $0) })) {
                    ForEach(profile.country.regions) { Text($0.title).tag($0.code) }
                }
            }
            Toggle(isOn: $profile.chargesTaxes) {
                Text("Charge tax")
                Text("Turn off if the business isn't registered for tax; add the mention your country asks for to the terms below")
                    .font(.caption).foregroundStyle(.secondary)
            }
            if profile.chargesTaxes {
                taxes
            }
        } header: {
            Text("Taxes")
        } footer: {
            HStack(alignment: .firstTextBaseline) {
                Text(footer)
                    .font(.callout)
                    .foregroundStyle(.secondary)
                Spacer()
                Button("Use Standard Rates") { profile.useStandardTaxes() }
                    .help("Put back the standard rates; numbers stay")
            }
        }
    }

    private var currencyName: String { Locale.current.localizedString(forCurrencyCode: profile.country.currencyCode) ?? profile.country.currencyCode }

    private var footer: LocalizedStringKey {
        switch profile.country {
        case .unitedStates: "The state's base rate is filled in. Check your rates with your state."
        case .canada: "The standard rates for the province are filled in."
        default: "The country's standard rate is filled in. Check it with your tax office."
        }
    }

    @ViewBuilder private var taxes: some View {
        if profile.taxes.isEmpty {
            LabeledContent("Sales tax") {
                Text(profile.country == .unitedStates ? "None at the state level" : "None").foregroundStyle(.secondary)
            }
        }
        ForEach($profile.taxes, id: \.kind) { $tax in
            LabeledContent {
                HStack(spacing: Space.sm) {
                    if tax.kind.hasOwnNumber {
                        TextField("Registration number", text: $tax.number, prompt: Text("Registration number"))
                            .labelsHidden()
                            .help("Your \(tax.kind.title) number; it prints at the bottom of estimates and invoices")
                    }
                    PercentField(title: tax.kind.title, millionths: $tax.rate)
                }
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tax.kind.title)
                    Text("Prints as « \(tax.kind.name(.french)) » and “\(tax.kind.name(.english))”")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            // The only tax with an announced end for used goods. In this ForEach, not one of its
            // own: two with the same ids in a section hide each other's rows.
            if tax.kind == .qst {
                Toggle(isOn: Binding(get: { !tax.exemptsUsed }, set: { tax.exemptsUsed = !$0 })) {
                    Text("Charge \(tax.kind.title) on used goods")
                    Text("Turn off only from the day the law allows it; parts and devices sold as Used are then billed without it")
                        .font(.caption).foregroundStyle(.secondary)
                }
            }
        }
        if profile.country == .unitedStates {
            LabeledContent {
                PercentField(title: String(localized: "Local rate"), millionths: $profile.localRate)
            } label: {
                Text("Local rate")
                Text("Your county and city rate, added to the state's").font(.caption).foregroundStyle(.secondary)
            }
            Toggle(isOn: $profile.taxesLabour) {
                Text("Tax labour")
                Text("Turn off where repair labour is not taxed: only parts are taxed then").font(.caption).foregroundStyle(.secondary)
            }
        }
        if !profile.taxes.isEmpty {
            Toggle(isOn: $profile.pricesIncludeTax) {
                Text("Prices include tax")
                Text("The price you type for parts and labour is what the customer pays").font(.caption).foregroundStyle(.secondary)
            }
        }
    }
}

/// A rate in millionths, typed as a percentage: 9.975 % is 99 750.
struct PercentField: View {
    let title: String
    @Binding var millionths: Int

    var body: some View {
        HStack(spacing: Space.xs) {
            TextField(title, value: Binding(get: { Decimal(millionths) / 10_000 },
                                            set: { millionths = BusinessSettings.millionths($0) }),
                      format: .number.precision(.fractionLength(0...4)))
                .labelsHidden()
                .multilineTextAlignment(.trailing)
                .frame(width: 64)
            Text(verbatim: "%").foregroundStyle(.secondary)
        }
    }
}
