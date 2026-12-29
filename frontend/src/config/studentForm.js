import { formatLabel } from '../utils/formatLabel';

export const choices = codes => codes.split(' ').map(value => ({ value, label: formatLabel(value) }));
export const relationships = choices('FATHER MOTHER BROTHER SISTER GRANDFATHER GRANDMOTHER UNCLE AUNT LEGAL_GUARDIAN OTHER');
export const gender = choices('MALE FEMALE OTHER PREFER_NOT_TO_SAY');
export const yesNo = [{ value: true, label: 'Yes' }, { value: false, label: 'No' }];
const yn = [{ value: 'Y', label: 'Yes' }, { value: 'N', label: 'No' }];
export const identity = [
  ['firstName', 'First name', 'text', 100], ['middleName', 'Middle name (optional)', 'text', 100],
  ['lastName', 'Last name', 'text', 100], ['singleName', 'Single name', 'check'],
  ['dateOfBirth', 'Date of birth', 'date'], ['gender', 'Gender', gender]
];
export const contact = [['relationship', 'Relationship', relationships], ['fullName', 'Full name', 'text', 200], ['mobile', 'Mobile', 'tel', 20]];
export const contactDetails = [
  ['email', 'Contact email', 'email'], ['preferredLanguage', 'Preferred language', 'text', 30], ['preferredChannel', 'Preferred contact method', choices('SMS APP EMAIL WHATSAPP')],
  ['occupation', 'Occupation'], ['organisationDesignation', 'Organisation and designation'], ['qualification', 'Qualification', 'QUALIFICATION'],
  ['addressText', 'Contact address'], ['annualIncome', 'Annual income'], ['governmentId', 'Contact government ID'],
  ['custodyNote', 'Custody notes', 'textarea'], ['feePayer', 'Pays fees', 'check'], ['canPickup', 'Authorised for pickup', 'check']
];
export const emergency = [['name', 'Name'], ['relation', 'Relationship to student'], ['phone', 'Phone', 'tel', 20]];
export const measurement = [['measuredOn', 'Measurement date', 'date'], ['heightCm', 'Height (cm)', 'number'], ['weightKg', 'Weight (kg)', 'number']];
const address = prefix => [
  [`${prefix}Line1`, 'Address line 1', 'text', 200], [`${prefix}Line2`, 'Landmark or line 2', 'text', 200],
  [`${prefix}City`, 'Village, town or city'], [`${prefix}District`, 'District'], [`${prefix}State`, 'State'],
  [`${prefix}PinCode`, 'PIN or postal code', 'text', 12], [`${prefix}Country`, 'Country']
];
export const groups = {
  personal: [
    ['Personal details', [
      ['nameAsPerGovtId', 'Name on government ID', 'text', 300], ['nickname', 'Preferred name'], ['nameLocalScript', 'Name in local script', 'text', 300],
      ['placeOfBirth', 'Place of birth', 'text', 200], ['nationalityCode', 'Nationality', 'NATIONALITY'], ['motherTongueCode', 'Mother tongue', 'MOTHER_TONGUE'],
      ['studentMobile', 'Student mobile', 'tel', 20], ['studentEmail', 'Student email', 'email'], ['bloodGroup', 'Blood group', 'text', 20],
      ['identificationMarks', 'Identification marks'], ['specialNeeds', 'Additional support needed?', yn], ['specialNeedsType', 'Support needed']
    ]],
    ['Background and identification', [
      ['religion', 'Religion'], ['socialCategory', 'Social category', choices('GENERAL SC ST OBC EWS')], ['minorityStatus', 'Minority status', yn],
      ['categoryBenefitClaimed', 'Claiming a category benefit?', yesNo], ['birthCertificateNumber', 'Birth certificate number', 'text', 50],
      ['pen', 'Permanent education number (PEN)'], ['apaar', 'APAAR ID'], ['governmentIdConsent', 'Consent to record government ID', 'check'],
      ['governmentId', 'Government ID']
    ]]
  ],
  address: [
    ['Current address', address('current')], ['Permanent address', [['permanentSameAsCurrent', 'Same as current address?', yesNo], ...address('permanent')]],
    ['Home and contact', [['residenceType', 'Residence type', choices('OWN RENTED HOSTEL OTHER')], ['urbanRural', 'Area', choices('URBAN RURAL')],
      ['alternateContactNumber', 'Alternate number', 'tel', 20], ['familyEmail', 'Family email', 'email'],
      ['mapLatitude', 'Latitude', 'number'], ['mapLongitude', 'Longitude', 'number']]]
  ],
  'previous-institution': [
    ['Previous institution', [['firstTimeAdmission', 'First school or college?', yesNo], ['institutionName', 'School or college name', 'text', 200],
      ['boardOrUniversity', 'Board or university', 'BOARD'], ['lastClassCompleted', 'Last class or course completed'],
      ['lastYearAttended', 'Last year attended', 'text', 20], ['tcNumber', 'Transfer certificate number', 'text', 50],
      ['tcDate', 'Transfer certificate date', 'date'], ['addressCity', 'City'], ['mediumOfInstruction', 'Medium of instruction', 'MEDIUM'],
      ['lastResult', 'Last result'], ['reasonForLeaving', 'Reason for leaving'], ['languagesStudied', 'Languages studied'],
      ['registrationNumber', 'Registration number'], ['achievements', 'Achievements', 'textarea'], ['coCurricularInterests', 'Interests'],
      ['learningSupportNote', 'Learning support notes', 'textarea']]]
  ],
  health: [
    ['Guardian consent', [['emergencyTreatmentConsent', 'Emergency treatment consent', yesNo]]],
    ['Emergency care', [['allergies', 'Allergies'], ['chronicConditions', 'Ongoing conditions'], ['medication', 'Medication'],
      ['hospitalDoctorName', 'Hospital or doctor'], ['hospitalDoctorPhone', 'Hospital or doctor phone', 'tel', 20],
      ['dietaryRestrictions', 'Dietary restrictions'], ['vaccinationNote', 'Vaccination notes', 'textarea']]],
    ['Support and insurance', [['visionHearingSpeech', 'Vision, hearing or speech'], ['disabilityType', 'Disability type'],
      ['disabilityPercent', 'Disability (%)'], ['disabilityCertificateDetails', 'Disability certificate details'], ['supportPlan', 'Support plan', 'textarea'],
      ['insuranceProvider', 'Insurance provider'], ['insurancePolicyNumber', 'Policy number'], ['counsellingNote', 'Counselling notes', 'textarea']]]
  ]
};
export const protectedFields = new Set(['religion', 'socialCategory', 'minorityStatus', 'bloodGroup', 'specialNeeds', 'specialNeedsType',
  'governmentId', 'pen', 'apaar', 'annualIncome', 'custodyNote', 'learningSupportNote', ...groups.health.slice(1).flatMap(([, list]) => list.map(([key]) => key))]);
