package EmployeeManagementSystem.aiservice;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class DocumentIngestionService {

    private final DataLoader dataLoader;
    private final DataTransformer dataTransformer;
    private final VectorStore vectorStore;

    public DocumentIngestionService() {
        this(null, null, null);
    }

    @Autowired
    public DocumentIngestionService(
            DataLoader dataLoader,
            DataTransformer dataTransformer,
            VectorStore vectorStore) {
        this.dataLoader = dataLoader;
        this.dataTransformer = dataTransformer;
        this.vectorStore = vectorStore;
    }

    public int ingestPdf() {
        List<Document> documents = dataLoader.loadDocumentsFromPdf();
        List<Document> chunks = dataTransformer.transform(documents);
        addChunks(chunks);
        return chunks.size();
    }

    public int ingestPdf(Resource resource) {
        List<Document> documents = dataLoader.loadDocumentsFromPdf(resource);
        List<Document> chunks = dataTransformer.transform(documents);
        addChunks(chunks);
        return chunks.size();
    }

    private void addChunks(List<Document> chunks) {
        if (chunks.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "The PDF does not contain readable policy text.");
        }
        vectorStore.add(chunks);
    }
}