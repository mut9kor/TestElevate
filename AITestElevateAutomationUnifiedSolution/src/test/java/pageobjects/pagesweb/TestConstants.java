package pageobjects.pagesweb;

public enum TestConstants {
    // Tab names
    TAB_SERVICE_ASSIST("Service assist"),
    TAB_ALARMS("Alarms"),
    TAB_MAINTENANCE("Maintenance"),
    TAB_MONITORING("Monitoring"),
    TAB_PLANNING("Planning"),
    TAB_FLEETS("Fleets"),
    TAB_SITES("Sites"),

    //DemoCompanies
    DEMO_ROLLS_ROYCE_COMPANY("Rolls-Royce Demo Company (Company)"),
    COLUMN_COMPANY("Company"),
    BTN_SKIP_FOR_NOW("Skip for now"),
    BTN_CONFIRM("Confirm"),
    BTN_CANCEL("Cancel"),
    HEADER_DATA_LICENSE("Data licence agreement"),
    HEADER_DATA_ACCESS("Data access agreement"),
    DATA_ACCESS_POPUP_HEADER("Are you sure?"),
    ELIGIBILITY_POPUP_TITLE("Enable eligibility"),
    ELIGIBILITY_UPDATE_SUCCESS_MESSAGE("Eligibility enabled successfully"),
    EVENTS_GRID_DEFAULT_COLUMN_HEADERS("Fcode;Event name;Category;Monitoring status;Asset;Serial number;Parent asset;Start time;End time;Duration;Last occurred at;State"),
    MAINTENANCE_GRID_DEFAULT_COLUMN_HEADERS("Serial number;Task name;Description;Due in days by interval days compliance;Interval days;Due in operating hours by interval operating hours compliance;Interval hours;Maintenance plan name;Current operating hours of asset"),
    PLANNING_GRID_DEFAULT_COLUMN_HEADERS("Serial number;Top level asset name;Parent asset name;C4S-ticket;Title;C4S-phase;Maintenance plan name;Current operating hours of asset;Next maintenance due;Predicted date;Next maintenance level;Last maintenance date;Last service operating hours;Last maintenance level;Last maintenance level unit;Operator name;Location;MTU Attendance Date"),


    // Button names
    BTN_VIEW_PRODUCT_INFO("View product information"),
    BTN_APPLY("Apply"),
    BTN_START_TROUBLESHOOTING("Start troubleshooting"),
    BTN_CLOSE("Close"),
    BTN_SEND_FEEDBACK("Send feedback"),
    BTN_OPEN_IN_NEW_TAB("Open in a new tab"),
    BTN_END("End"),
    BTN_OPEN_SUMMARY("Open summary"),
    BTN_OK("OK"),
    BTN_SAVE_TO_FAVORITES("Save to favorites"),
    BTN_SAVE("Save"),
    BTN_DELETE("Delete"),
    BTN_CHECK_HISTORY("Check history"),
    BTN_EXPORT("Export"),
    BTN_BACK("Back"),
    BTN_ADD("Add"),
    BTN_INDIVIDUAL_VIEW("Individual view"),
    BTN_ADD_EQUIPMENT("Add equipment"),
    BTN_ADD_ASSET("Add asset"),
    BTN_API_USER_DETAILS("API user details"),
    HEADER_CREATE_API_USER("Create API User"),
    HEADER_API_USER("API User Settings"),
    BTN_REJECT("Reject"),
    BTN_AGREE("Agree"),
    BTN_CREATE_USER("Create User"),

    CLEAR_ALL("Clear all"),
    CLEAR("Clear"),
    CHECK_HISTORY("Check history"),
    GET_HISTORY("Get history"),

    //Headers
    HEADER_PRODUCT_SPECIFIC_INFO("Product specific information"),
    HEADER_VALID_ENGINE_TYPES("Valid engine types"),
    HEADER_VALID_PRODUCT_TYPES("Valid product types"),
    HEADER_PRODUCT_SPECIFIC_INFORMATION("Product-specific information"),


    // Field names / column names
    COLUMN_NAME("Name"),
    COLUMN_ASSET_NAME("Asset name"),
    COLUMN_ALARM_ID("Alarm ID"),
    COLUMN_ERROR_PATTERN("Error pattern"),
    COLUMN_DATA_ACCESS("Data access"),
    COLUMN_FLEETS_AND_SITES("Fleets and sites"),
    COLUMN_ASSETS_AND_EQUIPMENT("Assets and equipment"),

    //PROPERTY
    PROPERTY_DATA_FLOW_STATUS("Data flow status:"),
    PROPERTY_MATERIAL_NUMBER("Material number"),
    VALUE_MATERIAL_NUMBER("GAS_ENGINE_SYSTEM"),

    // Feedback questions & messages
    FEEDBACK_Q_SOLVED("Did this troubleshooting solve your problem?"),
    FEEDBACK_Q_SATISFIED("How satisfied were you with the provided solutions?"),
    FEEDBACK_Q_ADDITIONAL("Additional feedback:"),
    FEEDBACK_THANK_YOU("We thank you for your time spent taking this survey.\nYour response has been recorded."),

    //Guided Tour
    SKIP("Skip"),
    TAKE_A_TOUR("Take a tour"),
    NEXT("Next"),
    PREVIOUS("Previous"),
    FINISH("Finish"),
    SAVE_TO_FAVORITES("Save to favorites"),

    STEP_1_OF_4("1 of 4"),
    STEP_2_OF_4("2 of 4"),
    STEP_3_OF_4("3 of 4"),
    STEP_4_OF_4("4 of 4"),


    //Service Assist
    BTN_YES("Yes"),
    BTN_NO("No"),
    TAB_ERROR_PATTERNS("Error patterns"),
    TAB_EVENTS("Events"),


    //Fleet view
    UPDATE("Update"),
    COLUMNS("Columns"),
    SEARCH_TEXT("Calbe"),

    //Sites
    SITES_SEARCH_TEXT("site_Marine"),

    //Service jobs
    BTN_CREATE_TICKET("Create ticket"),

    //Maintenance Tab
    FIELD_SERIAL_NUMBER("Serial number"),
    FIELD_TASK_ID("Task ID"),

    //SortOptions
    SORT_ASCENDING("Ascending"),
    SORT_DESCENDING("Descending"),
    SORT_CLEAR("Clear Sorting"),

    //Admin Portal
    PROPERTY_EQUIPMENT_PARENT_COMPANY("Parent company"),
    PROPERTY_EQUIPMENT_APPLICATION("Application"),
    PROPERTY_EQUIPMENT_APPLICATION_VALUE("Power Gen"),
    PROPERTY_EQUIPMENT_TYPE("Type"),
    PROPERTY_EQUIPMENT_TYPE_VALUE("GenSet"),
    PROPERTY_ASSET_TYPE_VALUE("Vehicle"),
    PROPERTY_EQUIPMENT_MANUFACTURER("Manufacturer/OEM"),
    PROPERTY_EQUIPMENT_MANUFACTURER_VALUE("mtu"),
    PROPERTY_EQUIPMENT_MATERIAL_NUMBER("Material number/Classification Id"),
    PROPERTY_EQUIPMENT_MATERIAL_NUMBER_VALUE("GAS_ENGINE_SYSTEM"),
    EQUIPMENT_TOAST_MESSAGE("Equipment added successfully."),
    ASSET_TOAST_MESSAGE("Asset added successfully."),
    ASSET_DELETE_TOAST_MESSAGE("Asset deleted successfully."),
    PROPERTY_SELECT_COMPANY("Select Company"),
    PROPERTY_ASSET_MANAGEMENT("Asset Management"),
    ASSET_MANAGEMENT_VALUE("Basic Asset Management"),
    PROPERTY_EVENTS_AND_TELEMETRY("Events and Telemetry"),
    EVENTS_AND_TELEMETRY_VALUE("Advanced Events and Telemetry"),
    USER_TOAST_MESSAGE("Users invited successfully."),
    ASSET_CREATED_POPUP_TITLE("Asset Created"),
    ASSET_DELETE_POPUP_TITLE("Delete Asset"),
    BTN_ASSET_DELETE("Delete asset"),
    FLEET_TO_EXPAND("vg10"),
    TAB_ACTIVE("Active"),
    TAB_INACTIVE("Inactive"),
    ACTION_ENABLE_VALUE("Enable data access"),
    ACTION_DISABLE_VALUE("Disable data access"),
    TAB_DELETED("Deleted"),
    TAB_INVITED("Invited"),
    TAB_DEACTIVATED("Deactivated"),
    TAB_TECHNICAL_USERS("Technical users"),
    BTN_SIGN_IN("Sign in"),
    TAB_FLEETS_AND_SITES("Fleets and sites"),
    TAB_ASSETS("Assets"),
    TAB_USERS("Users"),
    TAB_COMPANIES("Companies"),
    BTN_ADD_COMPANY("Add Company"),
    BTN_INVITE_USERS("Invite Users"),
    SEARCH_PLACEHOLDER("Search..."),
    COLUMN_LEGAL_NAME("Legal Name"),
    COLUMN_NO_OF_USERS("No. of users"),
    COLUMN_MAIN_SERVICE_PARTNER("Main service partner"),
    COLUMN_SUBSCRIPTIONS("Subscriptions"),
    COLUMN_STATUS("Status"),
    STATUS_LICENSE_VALUE_ACCEPTED("Accepted"),
    STATUS_LICENSE_VALUE_NO_STATUS("No status"),
    COLUMN_ASSET_CATEGORY("Asset category"),
    COLUMN_CATEGORY("Category"),
    COLUMN_EMAIL_ID("Email Id"),
    COLUMN_EMAIL("Email"),
    COMPANY_RR_SOLUTIONS("Rolls-Royce Solutions"),
    PROPERTY_ENTER_EMAIL_ADDRESS("Enter email address"),
    COLUMN_USER_TYPE("User Type"),
    STATUS_UNVERIFIED("Unverified"),
    STATUS_INVITE_EXPIRED("Invite expired"),
    BTN_INVITE("Invite"),
    BTN_SUBMIT("Submit"),
    USER_TYPE_INTERNAL("Internal"),
    ASSET_CATEGORY("Asset"),
    CATEGORY_SITE_GROUP("Site Group"),
    STATUS_DEACTIVATED("Deactivated"),
    UNVERIFIED_SUBSCRIPTIONS("Default Plan"),
    DEACTIVATED_NA("NA"),
    PROPERTY_SIGNED_BY("Signed by"),
    VALUE_SIGNED_BY("GoUI_Automation User"),
    PROPERTY_SIGNED_AT("Signed at"),
    USERS_TECHNICAL_USERS_GRID_DEFAULT_COLUMN_HEADERS("Technical account ID;Actions;Company name;Created by;Created on"),

    //DLA
    EQUIPMENT_TYPE("GenSet"),
    CLASSIFICATION_ID_FOR_GAS_ENGINE_SYSTEM("552f1f5b-31ca-4b08-b0a3-a7f258ae57ce"),
    DCS_NOTES("signed by "),
    DCS_UPDATE_SUCCESS_MESSAGE("Data license agreement accepted successfully."),
    COMPANY_HAS_ACCEPTED("Company has accepted"),
    COMPANY_HAS_DECLINED("Company has declined"),
    COLUMN_COMPANY_NAME("Company name"),
    TECHNICAL_USERS_GRID_HEADERS("Technical account ID;Actions;Company name;Created by;Created on"),
    DATA_ACCESS_ENABLED("Data access enabled successfully.\n" +
            "Data for selected assets is now available via mtu Go API."),
    DATA_ACCESS_DISABLED("Data access disabled successfully.\n" +
            "Data for selected assets will no longer be available via mtu Go API."),
    DATA_ACCESS_INACTIVE_ASSET_ID("545101749"),
    VIEW_API_DOCUMENTATION("View API Documentation"),
    FORGOT_API_USER_PASSKEY("Forgot your API user passkey?"),
    DROPDOWN_VALUE_DATA_CONTRACT_SETTINGS("Data contract settings"),
    CREATE_API_USER_CONTENT("There is no API user currently added to your account. To use Data access for your assets you will have to create a new API User.\n" +
            "\n" +
            "Your ID and passkey are automatically generated and are random. Please make sure to copy and save your passkey in a secure place, as you will not be able to view it again once this screen is closed.\n" +
            "\n" +
            "If you lose your passkey, you will need to generate a new one. For your security, we cannot retrieve or reset the passkey for you."),
    CREATE_API_USER_CONTENT2("Please make sure to copy and save your passkey in a secure place, as you will not be able to view it again once this screen is closed."),
    API_USER_SETTINGS("If you lost your passkey, you will need to generate a new one using Forgot your API user passkey. For your security, we cannot retrieve or reset the passkey for you."),
    API_USER_ID("API user ID :"),
    API_USER_PASSWORD("API user password :"),
    COPY("Copied!"),
    API_USER_CREATION("API user has been successfully created."),
    ADMIN_USERS_GRID_DEFAULT_COLUMN_HEADERS("First Name;Last Name;Email Id;Actions;Roles;User Type;Company;Created On"),
    ADMIN_USERS_COLUMN_CHOOSER("Phone Number"),
    USERS_DEACTIVATED_DEFAULT_COLUMN_HEADERS("First Name;Last Name;Email Id;Actions;Roles;User Type;Company;Deactivated by;Deactivated on"),
    USERS_DEACTIVATE_ACTIONS_DROPDOWN_VALUES("Update details;Reactivate"),
    USERS_INVITED_DEFAULT_COLUMN_HEADERS("Email;Status;Actions;Roles;User Type;Company;Invited By;Invited On"),
    USERS_INVITED_ACTIONS_DROPDOWN_VALUES("Reinvite;Delete"),
    USERS_INVITED_ACTIONS_DROPDOWN_INVITED_VALUES("Delete;Manage user roles"),
    USERS_ACTIONS_DROPDOWN_VALUES("Update details;Manage user roles;Reassign company;Deactivate"),
    ADMIN_ASSETS_GRID_DEFAULT_COLUMN_HEADERS("Top level asset;Parent asset;Name;Type;Asset category;Actions;Equipment status;Serial number;EU Data act;Data access;Model number;Fleet/Site;Company"),
    ADMIN_ASSETS_COLUMN_CHOOSER("Equipment number;Material number/ Classification Id;Asset UUID;Material Number UUID;Product type;Series;Last updated date;Created on;Application;Asset manufacturer;Equipment manufacturer;Main service partner;IMO Number;MMSI Number;MAC Address;Version"),
    ADMIN_COMPANIES_COLUMN_CHOOSER("Address;Additional service partners;Country;Created on;OEM;Operators;Email;Phone number;Company website"),
    ADMIN_SITES_COLUMN_CHOOSER("Created on;Last updated on"),
    ADMIN_SITES_GRID_DEFAULT_COLUMN_HEADERS("Name;Description;Actions;Company;Serial Number/Project ID;Category;Main service partner;"),
    ADMIN_FLEETS_GRID_DEFAULT_COLUMN_HEADERS("Name;Description;Actions;Company;Main service partner"),
    DATA_ACCESS_GRID_DEFAULT_HEADERS("Name;Serial number;Type;Data access;Actions;Top level asset;Parent;Model number;Fleet/Site"),
    COMPANIES_GRID_DEFAULT_HEADERS("Legal Name;Roles;Status;Actions;SAP Debtor ID;Main service partner;No. of users;Subscriptions;MSA subscription expiry;Updated on");

    private final String value;

    TestConstants(String value) {
        this.value = value;
    }

    public String get() {
        return value;
    }
}
