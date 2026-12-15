/**
 * Google Apps Script for BOOTFEET Google Form -> Spring Boot Backend
 * Attach to your Google Form's linked Google Sheet (Extensions -> Apps Script)
 * Add an "On form submit" trigger pointing to onFormSubmit(e).
 */
const API_URL = "https://your-backend-domain.com/api/integrations/google-form";
const FORM_SECRET = "replace-with-your-GOOGLE_FORM_SECRET";

function onFormSubmit(e) {
  const responses = e.namedValues;

  // Match these keys to your exact Google Form question titles
  const payload = {
    name: (responses["Full Name"] || [""])[0].trim(),
    registerNo: (responses["Register Number"] || [""])[0].trim(),
    college: (responses["College"] || [""])[0].trim(),
    department: (responses["Department"] || [""])[0].trim(),
    year: (responses["Year"] || [""])[0].trim(),
    email: ((responses["Email"] || responses["Email Address"] || [""])[0]).trim(),
    phone: (responses["Phone Number"] || [""])[0].trim(),
    eventTitles: ((responses["Events Selected"] || [""])[0])
      .split(",")
      .map(function (s) { return s.trim(); })
      .filter(Boolean)
  };

  const options = {
    method: "post",
    contentType: "application/json",
    headers: {
      "X-FORM-SECRET": FORM_SECRET
    },
    payload: JSON.stringify(payload),
    muteHttpExceptions: true
  };

  const response = UrlFetchApp.fetch(API_URL, options);
  Logger.log("Status: " + response.getResponseCode() + " | Body: " + response.getContentText());
}
