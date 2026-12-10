package org.webteam.hgucgv.Attachment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.webteam.hgucgv.Attachment.entity.Attachment;

public interface AttachmentRepository extends JpaRepository<Attachment,Long> {
}
