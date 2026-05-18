package com.bioinf.compute.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Variant {
    private int pos;
    private String ref;
    private String alt;
    private String type;
    private int quality;
}
