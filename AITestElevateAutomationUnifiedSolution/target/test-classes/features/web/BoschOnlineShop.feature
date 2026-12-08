@Web @Bosch
Feature: Bosch Online Shopping
Bosch online shopping
Background:
Given Bosch Online Shop page is opened
Then user clicks on "Accept all"
Then user is able to see "Home Appliances" page
@Test-0001
Scenario: Verify Outlet locations
When user clicks on "Experience Bosch"
When user clicks on "Outlets"
Then user is able to see "Outlets" page
Then user is able to see "Locations" page
Then user is able to see "Mumbai" under Showroom
Then user is able to see "Delhi NCR" under Showroom
Then user is able to see "Kolkata" under Showroom
Then user is able to see "Hyderabad" under Showroom
@Test-0002
Scenario: Search for desired product and verify location page
When user clicks on "Search"
When user searches "Series 6 washing machine" product
When user adds to cart "Series 6 washing machine, front loader 9 kg 1200 rpm " product
Then user is able to see "Upgrade your product" page
When user clicks on "Continue to cart"
Then user is able to see "Your location" page

@Test-0004
Scenario Outline: Search for desired product, select and add to cart enter shipping details and verify Delivery Infiormation Page
When user clicks on "Search"
When user searches "Series 6 washing machine" product
When user adds to cart "Series 6 washing machine, front loader 9 kg 1200 rpm " product
Then user is able to see "Upgrade your product" page
When user clicks on "Continue to cart"
Then user is able to see "Your location" page
When user enters text in "Post Code" as <Post Code>
When user clicks on "Apply pin code"
When user clicks on "Continue to Checkout"
  When user clicks on "Continue as Guest"
  Then user is able to see "Shipping Information" page
When user selects dropdown "Title" as <Title>
When user enters text in "First Name" as <First Name>
When user enters text in "Last Name" as <Last Name>
When user enters text in "House Number" as <House Number>
When user enters text in "Building" as <Building>
When user enters text in "Street Name" as <Street Name>
When user selects dropdown "Select if commercial lift is available" as <Select if commercial lift is available>
When user selects dropdown "Please select your state or region" as <Please select your state or region>
When user enters text in "Floor number" as <Floor number>
When user enters text in "City" as <City>
When user enters text in "Mobile number" as <Mobile number>
When user enters text in "Email" as <Email>
When user clicks on "Save"
Then user is able to see "Delivery Information" page
Examples:
| Post Code  | Title  | First Name   | Last Name    | House Number  | Building | Street Name  | Select if commercial lift is available  | Please select your state or region                 | Floor number      | City            |  Mobile number |        Email              |
| 500008    |    Mr  |    Test            |          Name  |              12             |             2  |      Test Street | Yes                                          |   Andaman & Nicobar                                      | 1                         | TestCity     | 7992191882        | test@gmail.com |
@Test-0005
Scenario Outline: Search for desired product, select and add to cart enter shipping details and verify payment page
When user clicks on "Search"
When user searches "Series 6 washing machine" product
When user adds to cart "Series 6 washing machine, front loader 9 kg 1200 rpm " product
Then user is able to see "Upgrade your product" page
When user clicks on "Continue to cart"
Then user is able to see "Your location" page
When user enters text in "Post Code" as <Post Code>
When user clicks on "Apply pin code"
When user clicks on "Continue to Checkout"
  When user clicks on "Continue as guest"
  Then user is able to see "Shipping Information" page
  When user selects dropdown "Title" as <Title>
When user enters text in "First Name" as <First Name>
When user enters text in "Last Name" as <Last Name>
When user enters text in "House Number" as <House Number>
When user enters text in "Building" as <Building>
When user enters text in "Street Name" as <Street Name>
When user selects dropdown "Select if commercial lift is available" as <Select if commercial lift is available>
When user selects dropdown "Please select your state or region" as <Please select your state or region>
When user enters text in "Floor number" as <Floor number>
When user enters text in "City" as <City>
When user enters text in "Mobile number" as <Mobile number>
When user enters text in "Email" as <Email>
When user clicks on "Save"
Then user is able to see "Delivery Information" page
When user clicks on "Continue"
When user clicks on "Continue"
Then user is able to see "Please enter your payment information" page
Examples:
| Post Code  | Title  | First Name   | Last Name    | House Number  | Building | Street Name  | Select if commercial lift is available  | Please select your state or region                 | Floor number      | City            |  Mobile number |        Email              |
| 500008    |    Mr  |    Test            |          Name  |              12             |             2  |      Test Street | Yes                                          |   Andaman & Nicobar                                      | 1                         | TestCity     | 7992191882        | test@gmail.com |
@Test-0006
Scenario Outline: Search for desired product, verify product not avaiable
When user clicks on "Search"
When user searches "Series 6 washing machine" product
Then user is able to see "Product not available" page
Then user is able to see "Add to cart" button is disabled
Examples:
| Post Code |
| 580023    |
