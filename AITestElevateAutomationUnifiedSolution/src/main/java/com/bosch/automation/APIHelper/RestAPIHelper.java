package com.bosch.automation.APIHelper;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import com.bosch.automation.utilities.ApplicationProperties;
import com.google.gson.JsonObject;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.Assert;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;

public class RestAPIHelper {
    public ExtentTest logger;
    public ColumnNames columnNames;
    public PropertyNames propertyNames;
    public static ApplicationProperties properties = new ApplicationProperties();
    public static final Logger loggerSLF = LoggerFactory.getLogger(RestAPIHelper.class);
    public RestAPIHelper(ExtentTest logger){
        this.logger=logger;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }
    public Response getAPIResponse(String httpMethod, String httpsURL,
                                   Map<String,Object> headers, String requestBody) {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(httpsURL, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + httpsURL);

                switch (httpMethod.trim()) {
                    case "POST":
                        response = given().body(requestBody).headers(headers)
                                .baseUri(httpsURL).when().post().thenReturn();
                        break;

                    case "GET":
                        response = given().headers(headers)
                                .baseUri(httpsURL).when().get().thenReturn();
                        break;

                    case "PUT":
                        response = given().body(requestBody).headers(headers)
                                .baseUri(httpsURL).when().put().thenReturn();
                        break;

                    case "PATCH":
                        break;

                    case "DELETE":
                        response = given().body(requestBody).headers(headers)
                                .baseUri(httpsURL).when().delete().thenReturn();
                        break;
                    default:
                        Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
                }
            if (response != null) {
                log("Response received " + response.getBody().asString());
            }
            else {
                logWarning("Response received is null");
            }
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }

    public Response getAPIResponseWithoutLogs(String httpMethod, String httpsURL,
                                   Map<String,Object> headers, String requestBody) {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(httpsURL, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + httpsURL);

            switch (httpMethod.trim()) {
                case "POST":
                    response = given().body(requestBody).headers(headers)
                            .baseUri(httpsURL).when().post().thenReturn();
                    break;

                case "GET":
                    response = given().headers(headers)
                            .baseUri(httpsURL).when().get().thenReturn();
                    break;

                case "PUT":
                    response = given().body(requestBody).headers(headers)
                            .baseUri(httpsURL).when().put().thenReturn();
                    break;

                case "PATCH":
                    break;

                case "DELETE":
                    response = given().body(requestBody).headers(headers)
                            .baseUri(httpsURL).when().delete().thenReturn();
                    break;
                default:
                    Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
            }
            Assert.assertNotNull(response);
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }



    public Response getAPIResponseWithPathParams(String httpMethod,String httpURL,Map<String,Object> headers,String requestBody,Map<String,String> pathParams) {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(httpURL, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + httpURL);

            switch (httpMethod) {
                case "POST":
                    response = given().pathParams(pathParams).body(requestBody).headers(headers)
                            .when().post(httpURL).thenReturn();
                    break;

                case "GET":
                    response = given().pathParams(pathParams).body(requestBody).headers(headers)
                            .when().get(httpURL).thenReturn();
                    break;

                case "PUT":
                    response = given().pathParams(pathParams).body(requestBody).headers(headers)
                            .when().put(httpURL).thenReturn();
                    break;

                case "PATCH":
                    response = given().pathParams(pathParams).body(requestBody).headers(headers)
                            .when().patch(httpURL).thenReturn();
                    break;

                case "DELETE":
                    response = given().pathParams(pathParams).body(requestBody).headers(headers)
                              .when().delete(httpURL).thenReturn();
                /* response = given().pathParams(pathParams).body(requestBody).headers(headers)
                            .baseUri(httpURL).when().delete().thenReturn();*/
                    break;
                default:
                    Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
            }
            if (response != null) {
                log("Response received " + response.getBody().asString());
            }
            else {
                logWarning("Response received is null");
            }
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }
    public Response getAPIResponseWithQueryParams(String httpMethod,String endpoint,Map<String,Object> headers,String requestBody,Map<String,String> queryMap)
    {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(endpoint, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + endpoint);

            switch (httpMethod) {
                case "POST":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .baseUri(endpoint).when().post().thenReturn();
                    break;

                case "GET":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().get(endpoint).thenReturn();
                    break;

                case "PUT":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().put(endpoint).thenReturn();
                    break;

                case "PATCH":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().patch(endpoint).thenReturn();
                    break;

                case "DELETE":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .baseUri(endpoint).when().delete().thenReturn();
                    break;
                default:
                    Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
            }
            if (response != null) {
                log("Response received " + response.getBody().asString());
            }
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }
    public Response getAPIResponseWithQueryParamsWithoutLog(String httpMethod,String endpoint,Map<String,Object> headers,String requestBody,Map<String,String> queryMap)
    {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(endpoint, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + endpoint);

            switch (httpMethod) {
                case "POST":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .baseUri(endpoint).when().post().thenReturn();
                    break;

                case "GET":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().get(endpoint).thenReturn();
                    break;

                case "PUT":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().put(endpoint).thenReturn();
                    break;

                case "PATCH":
                    response = given().queryParams(queryMap).body(requestBody).headers(headers)
                            .when().patch(endpoint).thenReturn();
                    break;

                case "DELETE":
                    response = given().body(requestBody).headers(headers)
                            .baseUri(endpoint).when().delete().thenReturn();
                    break;
                default:
                    Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
            }
//            if (response != null) {
//                //log("Response received " + response.getBody().asString());
//            }
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }
    public Response getAPIResponseWithQueryAndPathParams(String httpMethod,String endpoint,Map<String,Object> headers,Map<String,String> queryMap,Map<String,String> pathMap)
    {
        Response response =	null;
        try {
            Assert.assertNotNull(httpMethod, "HTTP method cannot be null");
            Assert.assertNotNull(endpoint, "Endpoint URL cannot be null");
            log("Get API response for call with httpMethod :" + httpMethod + " and endpoint URL :" + endpoint);

            switch (httpMethod) {
                case "POST":

                    break;

                case "GET":
                    response = given().pathParams(pathMap).queryParams(queryMap).headers(headers)
                              .when().get(endpoint).thenReturn();
                    break;

                case "PUT":
                    break;

                case "PATCH":
                    break;

                case "DELETE":
                    break;
                default:
                    Assert.fail("Please choose valid HTTP method POST,GET,PUT or DELETE");
            }
            if (response != null) {
                log("Response received " + response.getBody().asString());
            }
        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return response;
    }


    public Map<String,Object> getHeaders(String authToken) {
        Map<String,Object> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + authToken);
        return headers;
    }


    public Map<String,Object> getHeaders(String username, String password,String baseURI) {
        Map<String,Object> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + getAuthToken(username,password,baseURI));
        return headers;
    }

    /**
     * Basic Authentication headers.
     ** @param username the username for authentication
     * @param password the password for authentication
     * @return headers configured with Basic Authentication
     *
     */
    public static Map<String, Object> createBasicAuthHeaders(String username, String password) {
        // Combine username and password to create a credentials string
        String credentials = username + ":" + password;
        // Encode the credentials in Base64
        String encodedCredentials = Base64.getEncoder().encodeToString(credentials.getBytes());

        // Create a map to store the headers
        Map<String, Object> headers = new HashMap<>();
        headers.put("Authorization", "Basic " + encodedCredentials);
        headers.put("Content-Type", "application/json");

        return headers;
    }

    public String getAuthToken(String username, String password,String baseURI) {
        Assert.assertNotNull(username, "username method cannot be null");
        Assert.assertNotNull(password, "password URL cannot be null");
        Assert.assertNotNull(baseURI, "baseURI URL cannot be null");
        String token = "";
        try {
            // Send POST request with form parameters
            Response response = given()
                    .contentType(ContentType.URLENC)
                    .formParam("username", username)
                    .formParam("password", password)
                    .formParam("client_id", properties.readProperty(propertyNames.Keycloack_Client_Id))
                    .formParam("grant_type", properties.readProperty(propertyNames.Keycloack_grant_type))
                    .baseUri(baseURI)
                    .when()
                    .post()
                    .thenReturn();
            // Check response status
            if (response.getStatusCode() != 200) {
                log("Failed to fetch token. Status code: " + response.getStatusCode());
                return null;
            }
            // Get token from response body
            token = response.jsonPath().getString("access_token");
            Assert.assertNotNull(token, "Token not found in response body.");

        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return token;
    }
    public  String getSandboxAuthToken(String username, String password,String baseURI) {
        Assert.assertNotNull(username, "username method cannot be null");
        Assert.assertNotNull(password, "password URL cannot be null");
        Assert.assertNotNull(baseURI, "baseURI URL cannot be null");
        String token = "";
        try {
            // Send POST request with form parameters
            Response response = given()
                    .contentType(ContentType.URLENC)
                    .formParam("username", username)
                    .formParam("password", password)
                    .formParam("client_id", properties.readProperty(propertyNames.Keycloack_Client_Id))
                    .formParam("grant_type", properties.readProperty(propertyNames.Keycloack_grant_type))
                    .baseUri(baseURI)
                    .when()
                    .post()
                    .thenReturn();
            // Check response status
            if (response.getStatusCode() != 200) {
                log("Failed to fetch token. Status code: " + response.getStatusCode());
                return null;
            }
            // Get token from response body
            token = response.jsonPath().getString("access_token");
            Assert.assertNotNull(token, "Token not found in response body.");

        }
        catch (Exception e){
            Assert.fail("Exception in getting the api response"+e.getMessage());
        }
        return token;
    }

    public String getNodeText(Response response,String node){
   JsonPath jsonPath = response.jsonPath();
    Assert.assertNotNull(response, "response method cannot be null");
    Assert.assertNotNull(node, "node URL cannot be null");
    Assert.assertNotNull(jsonPath.getString(node), "Unable to get node from response "+response +" node "+node);
    return jsonPath.get(node).toString();
    }

    public <T> T getNodeGeneric(Response response,String node){
        JsonPath jsonPath = response.jsonPath();
        Assert.assertNotNull(response, "response method cannot be null");
        Assert.assertNotNull(node, "node URL cannot be null");
       Assert.assertNotNull(jsonPath.getString(node), "Unable to get node from response "+response +" node "+node);
        return jsonPath.get(node);
    }

    public List<Object> getNodeList(Response response, String node){
        JsonPath jsonPath = response.jsonPath();
        Assert.assertNotNull(response, "response method cannot be null");
        Assert.assertNotNull(node, "node URL cannot be null");
        Assert.assertNotNull(jsonPath.getString(node), "Unable to get node from response "+response +" node "+node);
        return jsonPath.getList(node);
    }

    /**
     * Uploads a file as multipart/form-data via POST.
     * Used by UploadExcelReportToJira to attach reports to Jira tickets.
     */
    public Response postMultipartFile(String url, Map<String, Object> headers, File file) {
        Response response = null;
        try {
            Assert.assertNotNull(url, "Upload URL cannot be null");
            Assert.assertNotNull(file, "File to upload cannot be null");
            log("Uploading file: " + file.getName() + " to URL: " + url);

            // Remove Content-Type so RestAssured sets it automatically as multipart/form-data
            Map<String, Object> multipartHeaders = new HashMap<>(headers);
            multipartHeaders.remove("Content-Type");

            response = given()
                    .headers(multipartHeaders)
                    .multiPart("file", file)
                    .when()
                    .post(url)
                    .thenReturn();
          // log("Upload response: " + response.getBody().asString());
        } catch (Exception e) {
            logWarning("Exception during multipart file upload: " + e.getMessage());
            Assert.fail("Exception during multipart file upload: " + e.getMessage());
        }
        return response;
    }

    public void verifyResponseCode(String responseCode){
        Assert.assertEquals(responseCode, "200", "Response code is not 200 instead its " + responseCode);
        log("Response code is as expected "+responseCode);
    }

    public void verifyResponseCode(int responseCode, int expectedCode){
        Assert.assertEquals(responseCode, expectedCode, "Response code is not " + expectedCode + " instead its " + responseCode);
        log("Response code is as expected "+responseCode);
    }

    public void log(String message)
    {
        if (logger != null) logger.info(message);
        loggerSLF.info(message);
    }

    public void logWarning(String message)
    {
        if (logger != null) logger.warning(message);
        loggerSLF.warn(message);
    }

    public Map<String,String> getParameters(String paramKey1,String paramValue1,String paramKey2,String paramValue2){
        Assert.assertNotNull(paramKey1, "paramKey1  cannot be null");
        Assert.assertNotNull(paramKey2, "paramKey2  cannot be null");
        Map<String,String> params = new HashMap<>();
        params.put(paramKey1,paramValue1);
        params.put(paramKey2,paramValue2);
        return params;
    }
    public Map<String,String> getParameters(String paramKey1,String paramValue1) {
        Assert.assertNotNull(paramKey1, "paramKey1  cannot be null");
        Map<String, String> params = new HashMap<>();
        params.put(paramKey1, paramValue1);
        return params;
    }

     public Map<String,String> getQueryParameters(String queryKey1,String queryValue1,String queryValue2,String queryValue3, String queryValue4){
        Map<String,String> params = new HashMap<>();
        params.put(queryKey1,queryValue1+" or "+queryValue2+" or "+queryValue3+" or "+queryValue4);
        return params;
    }
    public Map<String,String> getQueryParameters(String queryKey1,String queryValue1,String queryValue2){
        Map<String,String> params = new HashMap<>();
        params.put(queryKey1,queryValue1+" "+queryValue2);
        return params;
    }

    public Map<String,String> getQueryParameters(String queryKey1,String queryValue1){
        Map<String,String> params = new HashMap<>();
        params.put(queryKey1,queryValue1);
        return params;
    }
    public Map<String,String> getQueryParameters(String queryKey1,String queryValue1,String queryKey2,String queryValue2){
        Map<String,String> params = new HashMap<>();
        params.put(queryKey1,queryValue1);
        params.put(queryKey2,queryValue2);
        return params;
    }
    public JsonObject getRequestPayload(String requestKey1,String requestValue1,String requestKey2,String requestValue2,String requestKey3,String requestValue3){
        JsonObject reqBody = new JsonObject();
        reqBody.addProperty(requestKey1,requestValue1);
        reqBody.addProperty(requestKey2,requestValue2);
        reqBody.addProperty(requestKey3,requestValue3);
        return reqBody;
    }

    public JsonObject getRequestPayload(String requestKey1,String requestValue1,String requestKey2,String requestValue2){
        JsonObject reqBody = new JsonObject();
        reqBody.addProperty(requestKey1,requestValue1);
        reqBody.addProperty(requestKey2,requestValue2);
        return reqBody;
    }


    public JsonObject getRequestPayload(String requestKey1,String requestValue1,String requestKey2,String requestValue2,String requestKey3,String requestValue3,String requestKey4,String requestValue4){
        JsonObject reqBody = new JsonObject();
        reqBody.addProperty(requestKey1,requestValue1);
        reqBody.addProperty(requestKey2,requestValue2);
        reqBody.addProperty(requestKey3,requestValue3);
        reqBody.addProperty(requestKey4,requestValue4);

        return reqBody;
    }
    public JsonObject getRequestPayload(String requestKey1,String requestValue1,String requestKey2,String requestValue2,String requestKey3,String requestValue3,String requestKey4,String requestValue4,String requestKey5, String requestValue5, String requestKey6, String requestValue6, String requestKey7, String requestValue7){
        JsonObject reqBody = new JsonObject();
        reqBody.addProperty(requestKey1,requestValue1);
        reqBody.addProperty(requestKey2,requestValue2);
        reqBody.addProperty(requestKey3,requestValue3);
        reqBody.addProperty(requestKey4,requestValue4);
        reqBody.addProperty(requestKey5,requestValue5);
        reqBody.addProperty(requestKey6,requestValue6);
        reqBody.addProperty(requestKey7,requestValue7);
        return reqBody;
    }

    public void verifyResult(Boolean condition, String message)
    {
        if(condition)log(message);
        else Assert.fail("Condition not satisfied for message  -: "+message);
    }


    public void hardWait(int timeInMilli) {
        if (timeInMilli <= 0) {
            throw new IllegalArgumentException("Wait time must be greater than zero.");
        }
        try {
            Thread.sleep(timeInMilli);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // Restore the interrupt status
            log("Thread was interrupted during sleep: " + e.getMessage());
        }
    }

    public String getRandomNumber(int rangeMin,int rangeMax)
    {
        Assert.assertNotEquals(rangeMin,rangeMax, "rangeMin  cannot be null");
        Random random = new Random();
        return String.valueOf(random.nextInt(rangeMin) + rangeMax);
    }

    public String getRandomAlphanumeric(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            int randomIndex = random.nextInt(chars.length());
            sb.append(chars.charAt(randomIndex));
        }
        return sb.toString();
    }

    public String extractValue(String jsonString, String key) {
        JsonPath jsonPath = new JsonPath(jsonString);
        Object extractedValue = jsonPath.get(key);
        if (extractedValue instanceof List) {
            return String.join(",", jsonPath.getList(key, String.class));
        }
        return extractedValue.toString();
    }

    public boolean comparePermissions(Object apiList, List<String> expectedList) {
        Set<String> apiSet;

        if (apiList instanceof List) {
            List<?> list = (List<?>) apiList;

            // Check if it's a nested list
            if (!list.isEmpty() && list.get(0) instanceof List) {
                apiSet = ((List<List<String>>) list).stream()
                        .flatMap(List::stream)
                        .collect(Collectors.toSet());
            } else {
                apiSet = new HashSet<>((List<String>) list);
            }
        } else {
            throw new IllegalArgumentException("Unsupported type for apiList: must be List<String> or List<List<String>>");
        }
        Set<String> expectedSet = expectedList.stream()
                .map(String::trim)
                .collect(Collectors.toSet());

        log("API List:" + apiSet);
        log("Expected list:" + expectedSet);

        return apiSet.equals(expectedSet);
    }

    public boolean compareStrings(String s1, String s2) {

    // Step 1: Convert expectedRole to Set
        Set<String> expectedRolesSet = new HashSet<>();
        for (String r : s1.split(",")) {
            expectedRolesSet.add(r.toLowerCase().trim());
        }

    // Step 2: Clean up response role and convert to Set
        Set<String> actualRolesSet = new HashSet<>();
        s2 = s2.replaceAll("[\\[\\]]", ""); // remove all square brackets
        for (String r : s2.split(",")) {
            actualRolesSet.add(r.toLowerCase().trim());
        }

    // Step 3: Compare sets
        return actualRolesSet.containsAll(expectedRolesSet);

    }

    public Map<String, String> getQueryMap(String paramKey1, String paramValue1, String paramKey2, String paramValue2, String paramKey3, String paramValue3) {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.putAll(getQueryParameters(paramKey1, paramValue1));
        queryParams.putAll(getQueryParameters(paramKey2, paramValue2));
        queryParams.putAll(getQueryParameters(paramKey3, paramValue3));
        return queryParams;
    }

    public Map<String, String> getQueryMap(String paramKey1, String paramValue1) {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.putAll(getQueryParameters(paramKey1, paramValue1));
        return queryParams;
    }

    public Map<String, String> getQueryMap(String paramKey1, String paramValue1,String paramKey2, String paramValue2) {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.putAll(getQueryParameters(paramKey1, paramValue1));
        queryParams.putAll(getQueryParameters(paramKey2, paramValue2));
        return queryParams;
    }
    public String getCurrentDateTimeAsString(String format,String timeZone) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        return dateFormat.format(date);
    }
    public String getCurrentDateTimeAsString(String format,String timeZone,int addTimeMinutes) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.MINUTE, addTimeMinutes);
        return dateFormat.format(timeObject.getTime());
    }

    public String getPastFutureDateTimeAsString(String format,String timeZone,int addTimeMonths) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.MONTH, addTimeMonths);
        return dateFormat.format(timeObject.getTime());
    }

    public String getPastFutureDateTimeAsStringDay(String format,String timeZone,int addDays) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.DATE, addDays);
        return dateFormat.format(timeObject.getTime());
    }

}
