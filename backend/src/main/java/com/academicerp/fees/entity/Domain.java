package com.academicerp.fees.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "domains")
public class Domain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "domain_id")
    private Integer id;

    @Column(name = "domain_name", nullable = false, unique = true, length = 100)
    private String name;

    protected Domain() { }

    public Domain(String name) { this.name = name; }

    public Integer getId() { return id; }
    public String getName() { return name; }
}
