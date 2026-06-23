package com.example.resource;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.elasticsearch.client.Request;
import org.elasticsearch.client.RestClient;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Path("/articles")
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("**")
public class ArticleResource {

    @Inject
    RestClient restClient;

    @Inject
    ObjectMapper objectMapper;

    // POST /articles — indeksuje nowy artykuł w ES
    @POST
    public Uni<Response> create(Map<String, String> body) throws IOException {
        String id = UUID.randomUUID().toString();

        Map<String, String> document = Map.of(
                "id", id,
                "title", body.getOrDefault("title", ""),
                "content", body.getOrDefault("content", "")
        );

        Request request = new Request("PUT", "/articles/_doc/" + id);
        request.setJsonEntity(objectMapper.writeValueAsString(document));

        restClient.performRequest(request);

        return Uni.createFrom().item(Response.ok(Map.of("id", id)).build());
    }

    // GET /articles/{id} — pobiera dokument po ID
    @GET
    @Path("/{id}")
    public Uni<Response> getById(@PathParam("id") String id) throws IOException {
        Request request = new Request("GET", "/articles/_doc/" + id);

        var esResponse = restClient.performRequest(request);
        var body = objectMapper.readValue(esResponse.getEntity().getContent(), Map.class);

        // ES zwraca dokument pod kluczem "_source"
        Object source = body.get("_source");
        return Uni.createFrom().item(Response.ok(source).build());
    }

    // GET /articles/search?q=quarkus — fulltext search po title i content
    @GET
    @Path("/search")
    public Uni<Response> search(@QueryParam("q") String q) throws IOException {
        // To jest ES Query DSL — pytamy o dopasowanie w polach title i content
        String query = """
                {
                  "query": {
                    "multi_match": {
                      "query": "%s",
                      "fields": ["title", "content"]
                    }
                  }
                }
                """.formatted(q);

        Request request = new Request("POST", "/articles/_search");
        request.setJsonEntity(query);

        var esResponse = restClient.performRequest(request);
        var responseBody = objectMapper.readValue(esResponse.getEntity().getContent(), Map.class);

        // ES zwraca wyniki pod hits.hits, każdy ma "_source" z naszym dokumentem
        var hits = (List) ((Map) responseBody.get("hits")).get("hits");
        return Uni.createFrom().item(Response.ok(hits).build());
    }

    // DELETE /articles/{id}
    @DELETE
    @Path("/{id}")
    public Uni<Response> delete(@PathParam("id") String id) throws IOException {
        Request request = new Request("DELETE", "/articles/_doc/" + id);
        restClient.performRequest(request);
        return Uni.createFrom().item(Response.noContent().build());
    }
}
