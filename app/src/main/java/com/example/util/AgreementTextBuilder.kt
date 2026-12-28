package com.example.util

import com.example.data.AgreementLanguage
import com.example.data.RentAgreement

data class FormattedAgreementDocument(
    val title: String,
    val subtitle: String,
    val firstPartyTitle: String,
    val firstPartyText: String,
    val secondPartyTitle: String,
    val secondPartyText: String,
    val termsTitle: String,
    val clauses: List<String>,
    val customTermsTitle: String,
    val customTermsBody: String,
    val witnessesLabel: String,
    val witnessesText: String,
    val landlordSignLabel: String,
    val tenantSignLabel: String,
    val nidSectionTitle: String,
    val nidFrontLabel: String,
    val nidBackLabel: String,
)

object AgreementTextBuilder {
    fun build(agreement: RentAgreement, currency: String = "৳"): FormattedAgreementDocument {
        val rent = FormatUtils.currency(agreement.monthlyRent, currency)
        val service = FormatUtils.currency(agreement.serviceCharge, currency)
        val deposit = FormatUtils.currency(agreement.securityDeposit, currency)
        val prop = agreement.propertyName.ifBlank { "Kazi Villa" }
        val floor = agreement.floor.ifBlank { "-" }
        val endTxt = agreement.endDate.ifBlank { "-" }

        return if (agreement.languageEnum == AgreementLanguage.BN) {
            val p1Details = buildString {
                append(agreement.landlordName.ifBlank { "-" })
                if (agreement.landlordFather.isNotBlank()) append(", পিতা/স্বামী: ${agreement.landlordFather}")
                if (agreement.landlordPhone.isNotBlank()) append(", মোবাইল: ${agreement.landlordPhone}")
                if (agreement.landlordNid.isNotBlank()) append(", NID নং: ${agreement.landlordNid}")
                if (agreement.propertyAddress.isNotBlank()) append(", ঠিকানা: ${agreement.propertyAddress}")
                append("।")
            }
            val p2Details = buildString {
                append(agreement.tenantName.ifBlank { "-" })
                if (agreement.tenantFather.isNotBlank()) append(", পিতা/স্বামী: ${agreement.tenantFather}")
                if (agreement.tenantPhone.isNotBlank()) append(", মোবাইল: ${agreement.tenantPhone}")
                if (agreement.tenantNid.isNotBlank()) append(", NID নং: ${agreement.tenantNid}")
                if (agreement.tenantOccupation.isNotBlank()) append(", পেশা/কর্মস্থল: ${agreement.tenantOccupation}")
                if (agreement.tenantPermanentAddress.isNotBlank()) append(", স্থায়ী ঠিকানা: ${agreement.tenantPermanentAddress}")
                if (agreement.emergencyContact.isNotBlank()) append(", জরুরি যোগাযোগ: ${agreement.emergencyContact}")
                append("।")
            }
            val clauses = listOf(
                "১. ফ্ল্যাট ও মেয়াদ: ১ম পক্ষের মালিকানাধীন $prop-এর ${agreement.unitNumber} নং ফ্ল্যাটটি ($floor তলা) ২য় পক্ষকে কেবল বসবাসের জন্য ${agreement.startDate} তারিখ থেকে ${agreement.durationMonths} মাস মেয়াদে ($endTxt পর্যন্ত) ভাড়া প্রদান করা হলো। উভয় পক্ষের সম্মতিতে মেয়াদ নবায়ন করা যাবে।",
                "২. মাসিক ভাড়া ও বিল: ফ্ল্যাটের মাসিক মূল ভাড়া $rent এবং সার্ভিস চার্জ $service। প্রতি মাসের ভাড়া ও সার্ভিস চার্জ মাস শেষে আগামী মাসের ১০ তারিখের মধ্যে পরিশোধ করতে হবে। বিদ্যুৎ, গ্যাস, পানি ও ইন্টারনেট বিল ব্যবহার অনুযায়ী ভাড়াটিয়া পৃথকভাবে পরিশোধ করবেন।",
                "৩. অগ্রিম (সিকিউরিটি ডিপোজিট): ভাড়াটিয়া চুক্তির সময় $deposit অগ্রিম জমা দিয়েছেন। ফ্ল্যাট ছাড়ার সময় বকেয়া ভাড়া, ইউটিলিটি বিল ও কোনো ক্ষয়ক্ষতি সমন্বয়ের পর অবশিষ্ট টাকা ফেরতযোগ্য হবে।",
                "৪. বাসা ছাড়ার নোটিশ: কোনো পক্ষ বাসা ছাড়তে বা খালি করতে চাইলে কমপক্ষে ${agreement.noticeDays} দিন পূর্বে লিখিত বা সরাসরি নোটিশ প্রদান করতে হবে।",
                "৫. ফ্ল্যাট ব্যবহার ও শৃঙ্খলা: ফ্ল্যাটটি কেবল পারিবারিক বসবাসের উদ্দেশ্যে ব্যবহার করতে হবে। ১ম পক্ষের লিখিত অনুমতি ছাড়া অন্য কাউকে সাব-লেট (পুনঃভাড়া) দেওয়া যাবে না এবং ভবনের কোনো কাঠামোগত পরিবর্তন করা যাবে না। অবৈধ বা অসামাজিক কোনো কর্মকাণ্ড সম্পূর্ণ নিষিদ্ধ।",
                "৬. NID ও তথ্য যাচাই: ভাড়াটিয়ার জাতীয় পরিচয়পত্রের (NID) উভয় দিকের কপি এই চুক্তিপত্রের সাথে সংযুক্ত থাকবে এবং প্রয়োজনে বাড়িওয়ালা/পুলিশ ভেরিফিকেশনের জন্য তথ্য ব্যবহার করতে পারবেন।",
                "৭. চুক্তি বাতিল: পরপর ২ মাস ভাড়া পরিশোধ না করলে বা চুক্তির কোনো শর্ত ভঙ্গ করলে ১ম পক্ষ নোটিশ দিয়ে চুক্তি বাতিল করে ফ্ল্যাট বুঝে নিতে পারবেন।",
            )
            val witnesses = listOfNotNull(
                agreement.witness1.takeIf { it.isNotBlank() }?.let { "১) $it" },
                agreement.witness2.takeIf { it.isNotBlank() }?.let { "২) $it" },
            ).joinToString("   •   ").ifBlank { "—" }

            FormattedAgreementDocument(
                title = "বাড়ি ভাড়ার চুক্তিপত্র",
                subtitle = "$prop • চুক্তির তারিখ: ${agreement.agreementDate}",
                firstPartyTitle = "১ম পক্ষ (বাড়িওয়ালা / মালিক)",
                firstPartyText = p1Details,
                secondPartyTitle = "২য় পক্ষ (ভাড়াটিয়া)",
                secondPartyText = p2Details,
                termsTitle = "চুক্তির শর্তাবলি",
                clauses = clauses,
                customTermsTitle = "অতিরিক্ত / বিশেষ শর্ত",
                customTermsBody = agreement.customTerms,
                witnessesLabel = "সাক্ষীগণ",
                witnessesText = witnesses,
                landlordSignLabel = "১ম পক্ষ (বাড়িওয়ালার স্বাক্ষর)",
                tenantSignLabel = "২য় পক্ষ (ভাড়াটিয়ার স্বাক্ষর)",
                nidSectionTitle = "সংযুক্তি: ভাড়াটিয়ার জাতীয় পরিচয়পত্র (NID)",
                nidFrontLabel = "NID সামনের অংশ (Front)",
                nidBackLabel = "NID পেছনের অংশ (Back)",
            )
        } else {
            val p1Details = buildString {
                append(agreement.landlordName.ifBlank { "-" })
                if (agreement.landlordFather.isNotBlank()) append(", S/O or W/O: ${agreement.landlordFather}")
                if (agreement.landlordPhone.isNotBlank()) append(", Phone: ${agreement.landlordPhone}")
                if (agreement.landlordNid.isNotBlank()) append(", NID No: ${agreement.landlordNid}")
                if (agreement.propertyAddress.isNotBlank()) append(", Address: ${agreement.propertyAddress}")
                append(".")
            }
            val p2Details = buildString {
                append(agreement.tenantName.ifBlank { "-" })
                if (agreement.tenantFather.isNotBlank()) append(", S/O or W/O: ${agreement.tenantFather}")
                if (agreement.tenantPhone.isNotBlank()) append(", Phone: ${agreement.tenantPhone}")
                if (agreement.tenantNid.isNotBlank()) append(", NID No: ${agreement.tenantNid}")
                if (agreement.tenantOccupation.isNotBlank()) append(", Occupation: ${agreement.tenantOccupation}")
                if (agreement.tenantPermanentAddress.isNotBlank()) append(", Permanent Address: ${agreement.tenantPermanentAddress}")
                if (agreement.emergencyContact.isNotBlank()) append(", Emergency Contact: ${agreement.emergencyContact}")
                append(".")
            }
            val clauses = listOf(
                "1. Premises & Term: The 1st Party agrees to let Flat/Unit ${agreement.unitNumber} (Floor: $floor) at $prop to the 2nd Party strictly for residential use for a period of ${agreement.durationMonths} months, starting from ${agreement.startDate} to $endTxt, renewable by mutual consent.",
                "2. Monthly Rent & Utilities: Monthly rent is $rent plus Service Charge $service. Each month's rent is payable by the 10th of the following month. Electricity, gas, water, and internet charges shall be paid separately by the Tenant as per usage/bills.",
                "3. Security Deposit (Advance): The Tenant has paid $deposit as refundable security deposit, to be refunded upon vacating after deducting any unpaid rent, utility dues, or damages beyond normal wear and tear.",
                "4. Notice Period: Either party wishing to terminate or vacate must serve at least ${agreement.noticeDays} days prior notice.",
                "5. Permitted Use & Conduct: The premises shall not be sub-let, structurally altered without written landlord permission, or used for any unlawful/anti-social activities.",
                "6. NID & Verification: Clear copies of the Tenant's National ID (Front & Back) are attached to this agreement for identity and lawful verification records.",
                "7. Default & Termination: Failure to pay rent for two consecutive months or violation of any clause entitles the Landlord to terminate this tenancy with notice.",
            )
            val witnesses = listOfNotNull(
                agreement.witness1.takeIf { it.isNotBlank() }?.let { "1) $it" },
                agreement.witness2.takeIf { it.isNotBlank() }?.let { "2) $it" },
            ).joinToString("   •   ").ifBlank { "—" }

            FormattedAgreementDocument(
                title = "HOUSE RENT AGREEMENT",
                subtitle = "$prop • Agreement Date: ${agreement.agreementDate}",
                firstPartyTitle = "1st Party (Landlord / Owner)",
                firstPartyText = p1Details,
                secondPartyTitle = "2nd Party (Tenant)",
                secondPartyText = p2Details,
                termsTitle = "Terms & Conditions",
                clauses = clauses,
                customTermsTitle = "Additional / Custom Clauses",
                customTermsBody = agreement.customTerms,
                witnessesLabel = "Witnesses",
                witnessesText = witnesses,
                landlordSignLabel = "1st Party (Landlord Signature)",
                tenantSignLabel = "2nd Party (Tenant Signature)",
                nidSectionTitle = "Attachment: Tenant National ID (NID)",
                nidFrontLabel = "NID Front Side",
                nidBackLabel = "NID Back Side",
            )
        }
    }
}
