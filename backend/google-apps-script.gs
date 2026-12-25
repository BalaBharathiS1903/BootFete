/**
 * Google Apps Script for BOOTFETE Google Form -> Spring Boot Backend
 * Attach to your Google Form's linked Google Sheet (Extensions -> Apps Script)
 * Add an "On form submit" trigger pointing to onFormSubmit(e).
 */
function onFormSubmit(e) {
  const props = PropertiesService.getScriptProperties();
  try {
    deliverForm_(e, props);
  } catch (failure) {
    // Never include responses, credentials or the webhook URL in alerts.
    const notice = "BOOTFETE registration needs review. Check the linked response and delivery history before replay."
      + (failure.name === "FormDeliveryError" ? " " + failure.message : "");
    const recipient = props.getProperty("BOOTFETE_ALERT_EMAIL");
    if (recipient) {
      try {
        MailApp.sendEmail(recipient, "BOOTFETE form delivery failed", notice);
      } catch (mailError) {
        throw new Error(notice + " The configured alert could not be sent.");
      }
    }
    throw new Error(notice);
  }
}

function deliveryError_(message) {
  const error = new Error(message);
  error.name = "FormDeliveryError";
  return error;
}

function deliverForm_(e, props) {
  const API_URL = props.getProperty("BOOTFETE_WEBHOOK_URL");
  const FORM_SECRET = props.getProperty("GOOGLE_FORM_SECRET");
  if (!/^https:\/\/[^/]+\/api\/integrations\/google-form$/.test(API_URL) || !FORM_SECRET)
    throw deliveryError_("Configure HTTPS webhook URL and form secret in Script Properties");
  const responses = e.namedValues;
  // The linked form requires eight answers. Older API clients retain their defaults.
  for (const field of ["Full Name", "Register Number", "College", "Department", "Year",
      "Email", "Phone Number", "Events Selected"]) {
    const alias = field === "Register Number" ? "Roll Number" : field === "Email" ? "Email Address" : field;
    const value = (responses[field] || responses[alias] || [])[0];
    if (typeof value !== "string" || !value.trim()) throw deliveryError_("Missing " + field);
  }

  const teamMembersRaw = ((responses["Team Members"] || [""])[0]).trim();
  const college = ((responses["College"] || [""])[0]).trim();
  const department = ((responses["Department"] || [""])[0]).trim();
  const year = ((responses["Year"] || [""])[0]).trim();

  // Optional format for Team Members column: "Name|RegNo|Email|Phone; Name2|RegNo2|Email2|Phone2"
  const members = teamMembersRaw
    ? teamMembersRaw.split(";").map(function (entry) {
        const parts = entry.trim().split("|");
        if (parts.length !== 4) throw deliveryError_("Each member needs name, register number, email and phone");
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

  // A timeout can follow a successful commit. Retry with the same delivery ID and body.
  for (let attempt = 0; attempt < 3; attempt++) {
    let code;
    try {
      code = UrlFetchApp.fetch(API_URL, options).getResponseCode();
    } catch (error) {
      if (attempt === 2) throw deliveryError_("Registration delivery failed. Check the submission before replay.");
    }
    if (code === 200) return;
    if (attempt === 2 || (code && code !== 429 && code < 500)) {
      throw deliveryError_("Registration requires review. HTTP " + code);
    }
    Utilities.sleep(1000 * Math.pow(2, attempt));
  }
}
