/**
 * Google Apps Script for BOOTFETE Google Form -> Spring Boot Backend
 * Attach to your Google Form's linked Google Sheet (Extensions -> Apps Script)
 * Add an "On form submit" trigger pointing to onFormSubmit(e).
 */
function onFormSubmit(e) {
  const props = PropertiesService.getScriptProperties();
  const API_URL = props.getProperty("BOOTFETE_WEBHOOK_URL");
  const FORM_SECRET = props.getProperty("GOOGLE_FORM_SECRET");
  if (!/^https:\/\/[^/]+\/api\/integrations\/google-form$/.test(API_URL) || !FORM_SECRET)
    throw new Error("Configure HTTPS webhook URL and form secret in Script Properties");
  const responses = e.namedValues;

  const teamMembersRaw = ((responses["Team Members"] || [""])[0]).trim();
  const college = ((responses["College"] || [""])[0] || "Bishop Heber College").trim();
  const department = ((responses["Department"] || [""])[0] || "MCA").trim();
  const year = ((responses["Year"] || [""])[0] || "I MCA").trim();

  // Optional format for Team Members column: "Name|RegNo|Email|Phone; Name2|RegNo2|Email2|Phone2"
  const members = teamMembersRaw
    ? teamMembersRaw.split(";").map(function (entry) {
        const parts = entry.trim().split("|");
        if (parts.length !== 4) throw new Error("Each member needs name, register number, email and phone");
        return {
          name: parts[0].trim(),
          registerNo: parts[1].trim(),
          college: college,
          department: department,
          year: year,
          email: parts[2].trim(),
          phone: parts[3].trim()
        };
      }).filter(Boolean)
    : [];

  const payload = {
    name: (responses["Full Name"] || [""])[0].trim(),
    registerNo: (responses["Register Number"] || responses["Roll Number"] || [""])[0].trim(),
    college: college,
    department: department,
    year: year,
    email: ((responses["Email"] || responses["Email Address"] || [""])[0]).trim(),
    phone: (responses["Phone Number"] || [""])[0].trim(),
    teamName: ((responses["Team Name"] || [""])[0]).trim(),
    members: members,
    eventTitles: ((responses["Events Selected"] || [""])[0])
      .split(",")
      .map(function (s) { return s.trim(); })
      .filter(Boolean)
  };

  const identity = [e.source.getId(), e.range.getSheet().getSheetId(), e.range.getRow(), e.values[0]].join(":");
  const delivery = Utilities.base64EncodeWebSafe(Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256, identity, Utilities.Charset.UTF_8)).replace(/=+$/, "");
  const options = {
    method: "post",
    contentType: "application/json",
    headers: {
      "X-FORM-SECRET": FORM_SECRET,
      "X-FORM-DELIVERY-ID": delivery
    },
    payload: JSON.stringify(payload),
    followRedirects: false,
    muteHttpExceptions: true
  };

  const response = UrlFetchApp.fetch(API_URL, options);
  const code = response.getResponseCode();
  if (code !== 200) throw new Error("Registration requires review. HTTP " + code);
}
