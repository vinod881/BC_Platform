package com.bcmanager.messaging;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, Long> {

    Optional<MessageTemplate> findByCodeAndLanguage(String code, String language);

    List<MessageTemplate> findAllByOrderByCodeAscLanguageAsc();
}
