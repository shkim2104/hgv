package org.webteam.hgucgv.club.entity;

import jakarta.persistence.*;
import org.webteam.hgucgv.user.entity.User;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "clubs")
public class Club {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 2000)
    private String description;

    @OneToMany(mappedBy = "club")
    private List<User> users = new ArrayList<>();

    protected Club() {
    }

    public Club(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }

    public void update(String name, String description) {
        this.name = name;
        this.description = description;
    }
}
