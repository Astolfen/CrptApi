package org.example;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class CrptApi {
    private final TimeUnit timeUnit;
    private final int requestLimit;

    private final String baseUrl = "https://ismp.crpt.ru";
    private final String contentType = "application/json";
    private final String token = "<token>";

    private final Semaphore semaphore;
    private final ScheduledExecutorService scheduler;


    private final HttpClient httpClient = HttpClient.newHttpClient();

    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        this.timeUnit = timeUnit;
        this.requestLimit = requestLimit;

        if (requestLimit < 0) {
            throw new IllegalArgumentException();
        }

        semaphore = new Semaphore(requestLimit);
        scheduler = Executors.newScheduledThreadPool(1);


        long intervalMillis = timeUnit.toMillis(1);
        scheduler.scheduleAtFixedRate(() -> {
            int releasedPermits = requestLimit - semaphore.availablePermits();
            if (releasedPermits > 0) {
                semaphore.release(releasedPermits);

            }
        },intervalMillis,intervalMillis,TimeUnit.MILLISECONDS);
    }

    public ApiResponse createDocument(Object document, String signature) throws IOException, InterruptedException {
        if (document == null || document instanceof Document || signature == null) {
            throw new IllegalArgumentException();
        }

        acquirePermit();

        Document doc = (Document) document;

        ProductGroup group = doc.getGroupe();
        if (group == null) {
            group = ProductGroup.CLOTHES;
        }

        URI uri = URI.create(baseUrl + "/api/v3/lk/documents/create" + "?pg=" + group.getCode());

        ObjectMapper objectMapper = new ObjectMapper();
        String json = objectMapper.writeValueAsString(document);
        String body = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));

        RequestBody requestBody = new RequestBody(body, signature);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .header("Content-Type", contentType)
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        return new ApiResponse(response.statusCode(), response.body());
    }

    private void acquirePermit() throws InterruptedException {
        semaphore.acquire();
    }

    public class Description {
        private String participantInn;

        public Description(String participantInn) {
            this.participantInn = participantInn;
        }

        public String getParticipantInn() {
            return participantInn;
        }

        public void setParticipantInn(String participantInn) {
            this.participantInn = participantInn;
        }
    }

    public class Document {
        private Description description;
        private String doc_id;
        private String doc_status;
        private String doc_type;
        private boolean importRequest;
        private String owner_inn;
        private String participant_inn;
        private String producer_inn;
        //"2020-01-23
        private String production_date;
        private String production_type;
        private List<Product> products;
        //"2020-01-23
        private String reg_date;
        private String reg_number;

        public Document(Description description, String doc_id, String doc_status, String doc_type,
                        boolean importRequest, String owner_inn, String participant_inn, String producer_inn,
                        String production_date, String production_type, List<Product> products, String reg_date,
                        String reg_number) {
            this.description = description;
            this.doc_id = doc_id;
            this.doc_status = doc_status;
            this.doc_type = doc_type;
            this.importRequest = importRequest;
            this.owner_inn = owner_inn;
            this.participant_inn = participant_inn;
            this.producer_inn = producer_inn;
            this.production_date = production_date;
            this.production_type = production_type;
            this.products = products;
            this.reg_date = reg_date;
            this.reg_number = reg_number;
        }

        public Description getDescription() {
            return description;
        }

        public void setDescription(Description description) {
            this.description = description;
        }

        public String getDoc_id() {
            return doc_id;
        }

        public void setDoc_id(String doc_id) {
            this.doc_id = doc_id;
        }

        public String getDoc_status() {
            return doc_status;
        }

        public void setDoc_status(String doc_status) {
            this.doc_status = doc_status;
        }

        public String getDoc_type() {
            return doc_type;
        }

        public void setDoc_type(String doc_type) {
            this.doc_type = doc_type;
        }

        public boolean isImportRequest() {
            return importRequest;
        }

        public void setImportRequest(boolean importRequest) {
            this.importRequest = importRequest;
        }

        public String getOwner_inn() {
            return owner_inn;
        }

        public void setOwner_inn(String owner_inn) {
            this.owner_inn = owner_inn;
        }

        public String getParticipant_inn() {
            return participant_inn;
        }

        public void setParticipant_inn(String participant_inn) {
            this.participant_inn = participant_inn;
        }

        public String getProducer_inn() {
            return producer_inn;
        }

        public void setProducer_inn(String producer_inn) {
            this.producer_inn = producer_inn;
        }

        public String getProduction_date() {
            return production_date;
        }

        public void setProduction_date(String production_date) {
            this.production_date = production_date;
        }

        public String getProduction_type() {
            return production_type;
        }

        public void setProduction_type(String production_type) {
            this.production_type = production_type;
        }

        public List<Product> getProducts() {
            return products;
        }

        public void setProducts(List<Product> products) {
            this.products = products;
        }

        public String getReg_date() {
            return reg_date;
        }

        public void setReg_date(String reg_date) {
            this.reg_date = reg_date;
        }

        public String getReg_number() {
            return reg_number;
        }

        public void setReg_number(String reg_number) {
            this.reg_number = reg_number;
        }

        public ProductGroup getGroupe() {
            Integer max_type = products.stream().map(pr -> Integer.parseInt(pr.getTnved_code()))
                    .collect(Collectors.groupingBy(n -> n, Collectors.counting()))
                    .entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);

            if (max_type == null) {
                max_type = 1;
            }
            return ProductGroup.findByIntCode(max_type);
        }
    }

    public class Product {
        private String certificate_document;
        //"2020-01-23
        private String certificate_document_date;
        private String certificate_document_number;
        private String owner_inn;
        private String producer_inn;
        //"2020-01-23
        private String production_date;
        //код типа продукта
        private String tnved_code;
        private String uit_code;
        private String uitu_code;

        public Product(String certificate_document, String certificate_document_date, String certificate_document_number,
                       String owner_inn, String producer_inn, String production_date, String tnved_code,
                       String uit_code, String uitu_code) {
            this.certificate_document = certificate_document;
            this.certificate_document_date = certificate_document_date;
            this.certificate_document_number = certificate_document_number;
            this.owner_inn = owner_inn;
            this.producer_inn = producer_inn;
            this.production_date = production_date;
            this.tnved_code = tnved_code;
            this.uit_code = uit_code;
            this.uitu_code = uitu_code;
        }

        public String getCertificate_document() {
            return certificate_document;
        }

        public void setCertificate_document(String certificate_document) {
            this.certificate_document = certificate_document;
        }

        public String getCertificate_document_date() {
            return certificate_document_date;
        }

        public void setCertificate_document_date(String certificate_document_date) {
            this.certificate_document_date = certificate_document_date;
        }

        public String getCertificate_document_number() {
            return certificate_document_number;
        }

        public void setCertificate_document_number(String certificate_document_number) {
            this.certificate_document_number = certificate_document_number;
        }

        public String getOwner_inn() {
            return owner_inn;
        }

        public void setOwner_inn(String owner_inn) {
            this.owner_inn = owner_inn;
        }

        public String getProducer_inn() {
            return producer_inn;
        }

        public void setProducer_inn(String producer_inn) {
            this.producer_inn = producer_inn;
        }

        public String getProduction_date() {
            return production_date;
        }

        public void setProduction_date(String production_date) {
            this.production_date = production_date;
        }

        public String getTnved_code() {
            return tnved_code;
        }

        public void setTnved_code(String tnved_code) {
            this.tnved_code = tnved_code;
        }

        public String getUit_code() {
            return uit_code;
        }

        public void setUit_code(String uit_code) {
            this.uit_code = uit_code;
        }

        public String getUitu_code() {
            return uitu_code;
        }

        public void setUitu_code(String uitu_code) {
            this.uitu_code = uitu_code;
        }
    }

    public class RequestBody {
        //Base64
        private final String product_document;
        private final String signature;

        public RequestBody(String product_document, String signature) {
            this.product_document = product_document;
            this.signature = signature;
        }

        @Override
        public String toString() {
            return String.format("{ \"product_document\": \"%s\", " +
                    "\"document_format\": \"MANUAL\", \"type\": \"LP_INTRODUCE_GOODS\", " +
                    "\"signature\": \"%s\" }", product_document, signature);
        }
    }

    public enum ProductGroup {
        CLOTHES("clothes", 1),
        SHOES("shoes", 2),
        TOBACCO("tobacco", 3),
        PERFUMERY("perfumery", 4),
        TIRES("tires", 5),
        ELECTRONICS("electronics", 6),
        PHARMA("pharma", 7),
        MILK("milk", 8),
        BICYCLE("bicycle", 9),
        WHEELCHAIRS("wheelchairs", 10);


        private final String code;
        private final int int_code;

        ProductGroup(String code, int int_code) {
            this.code = code;
            this.int_code = int_code;
        }

        public static ProductGroup findByIntCode(int intCode) {
            for (ProductGroup value : values()) {
                if (value.int_code == intCode) {
                    return value;
                }
            }
            return null;
        }

        public String getCode() {
            return code;
        }

        public int getInt_code() {
            return int_code;
        }
    }

    public class ApiResponse {
        private final int statusCode;
        private final String body;

        public ApiResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }

        public int getStatusCode() {
            return statusCode;
        }

        public String getBody() {
            return body;
        }

        @Override
        public String toString() {
            return "{statusCode=" + statusCode +
                    ", body='" + body + "\'}";
        }
    }
}
