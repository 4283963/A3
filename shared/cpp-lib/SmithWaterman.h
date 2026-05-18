#ifndef SMITH_WATERMAN_H
#define SMITH_WATERMAN_H

#include <string>
#include <vector>
#include <jni.h>

struct AlignmentResult {
    int score;
    int startPosRef;
    int startPosQuery;
    int endPosRef;
    int endPosQuery;
    std::string alignedRef;
    std::string alignedQuery;
    std::string cigar;
};

struct Variant {
    int pos;
    std::string ref;
    std::string alt;
    std::string type;
    int quality;
};

class SmithWaterman {
public:
    SmithWaterman(int match = 2, int mismatch = -1, int gapOpen = -2, int gapExtend = -1);
    
    AlignmentResult align(const std::string& ref, const std::string& query);
    
    std::vector<Variant> callVariants(const std::string& ref, const std::string& query, 
                                       const AlignmentResult& alignment);
    
    std::vector<Variant> processFastqChunk(const std::string& refSequence, 
                                           const std::vector<std::string>& reads);

private:
    int matchScore;
    int mismatchScore;
    int gapOpenScore;
    int gapExtendScore;
    
    int max3(int a, int b, int c);
    std::string generateCigar(const std::string& alignedRef, const std::string& alignedQuery);
};

extern "C" {
    JNIEXPORT jobjectArray JNICALL Java_com_bioinf_compute_SmithWatermanAligner_processReadsNative(
        JNIEnv* env, jobject obj, jstring refSequence, jobjectArray reads);
    
    JNIEXPORT void JNICALL Java_com_bioinf_compute_SmithWatermanAligner_releaseNativeMemory(
        JNIEnv* env, jobject obj);
}

#endif
