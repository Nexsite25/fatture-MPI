package com.pmi.fatture.service.migration;

import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

public interface ImportStrategy extends AutoCloseable {
    void connect(Map<String, String> connectionParams) throws Exception;

    List<Map<String, Object>> extract(ImportDataset dataset, Map<String, String> fieldMapping,
                                     LongConsumer progressCallback) throws Exception;

    List<String> availableFields(ImportDataset dataset) throws Exception;

    @Override
    void close() throws Exception;
}
