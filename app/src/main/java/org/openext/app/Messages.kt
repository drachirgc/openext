package org.openext.app

object Messages {
    fun id(code: String): Int = when (code) {
        "done" -> R.string.done
        "imported" -> R.string.imported
        "refreshed" -> R.string.refreshed
        "unchanged" -> R.string.unchanged
        "exported" -> R.string.exported
        "err_header" -> R.string.err_header
        "issue_header" -> R.string.issue_header
        "issue_quote" -> R.string.issue_quote
        "issue_columns" -> R.string.issue_columns
        "issue_name" -> R.string.issue_name
        "issue_extension" -> R.string.issue_extension
        "issue_number" -> R.string.issue_number
        "issue_conflict" -> R.string.issue_conflict
        "issue_vcard" -> R.string.issue_vcard
        "issue_vcard_phone" -> R.string.issue_vcard_phone
        "issue_vcard_encoding" -> R.string.issue_vcard_encoding
        "err_url" -> R.string.err_url
        "err_wifi" -> R.string.err_wifi
        "err_network" -> R.string.err_network
        "err_http" -> R.string.err_http
        "err_html" -> R.string.err_html
        "err_redirect" -> R.string.err_redirect
        "err_auth_redirect" -> R.string.err_auth_redirect
        "err_size" -> R.string.err_size
        "err_validation" -> R.string.err_validation
        "err_name" -> R.string.err_name
        "err_changed" -> R.string.err_changed
        "err_token" -> R.string.err_token
        "err_save" -> R.string.err_save
        "err_contacts" -> R.string.err_contacts
        "err_contacts_permission" -> R.string.err_contacts_permission
        "err_local_source" -> R.string.err_local_source
        "err_file" -> R.string.err_file
        else -> R.string.err_file
    }
}
