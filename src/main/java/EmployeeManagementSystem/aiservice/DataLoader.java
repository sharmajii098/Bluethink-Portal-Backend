package EmployeeManagementSystem.aiservice;

import org.springframework.ai.document.Document;
import org.springframework.core.io.Resource;

import java.util.List;

public interface DataLoader {

   // List<Document> loadDocumentsFromJson();

    List<Document> loadDocumentsFromPdf();

    List<Document> loadDocumentsFromPdf(Resource resource);

}
