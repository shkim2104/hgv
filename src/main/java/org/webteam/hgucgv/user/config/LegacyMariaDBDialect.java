package org.webteam.hgucgv.config;

import org.hibernate.dialect.MariaDBDialect;

/*
 * 학교 DB 서버(walab, MariaDB 10.1.48)용 Hibernate Dialect.
 *
 * 왜 필요한가
 *  - Hibernate 7 의 MariaDBDialect 는 MariaDB 10.6 이상을 가정하고
 *    "alter table if exists ..." 같은 SQL 을 만든다.
 *  - MariaDB 10.1 은 ALTER TABLE IF EXISTS 문법을 지원하지 않아서
 *    ddl-auto=update 로 컬럼/제약조건을 추가하려고 하면 전부 문법 오류가 나고 반영되지 않는다.
 *    (예: User 에 studentId 를 추가했는데 users.student_id 컬럼이 안 생겨 로그인이 실패함)
 *  - 아래 세 가지를 false 로 바꾸면 IF EXISTS 없이 "alter table users add column ..." 처럼 만들어서 10.1 에서도 동작한다.
 *
 * application.properties 의 spring.jpa.database-platform 에서 이 클래스를 지정한다.
 * DB 를 10.6 이상으로 바꾸면 이 클래스와 그 설정을 지워도 된다.
 */
public class LegacyMariaDBDialect extends MariaDBDialect {

    // alter table if exists users ... → alter table users ...
    @Override
    public boolean supportsIfExistsAfterAlterTable() {
        return false;
    }

    // drop constraint if exists FK... → drop constraint FK...
    @Override
    public boolean supportsIfExistsBeforeConstraintName() {
        return false;
    }

    // drop index if exists UK... → drop index UK...
    @Override
    public boolean supportsIfExistsBeforeIndexName() {
        return false;
    }
}
