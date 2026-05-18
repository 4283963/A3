#include "SmithWaterman.h"
#include <algorithm>
#include <cstring>
#include <sstream>
#include <unordered_map>
#include <mutex>

static std::unordered_map<jlong, std::vector<std::string>*> stringCache;
static std::mutex cacheMutex;
static jlong nextHandle = 1;

SmithWaterman::SmithWaterman(int match, int mismatch, int gapOpen, int gapExtend)
    : matchScore(match), mismatchScore(mismatch), gapOpenScore(gapOpen), gapExtendScore(gapExtend) {}

int SmithWaterman::max3(int a, int b, int c) {
    return std::max(std::max(a, b), c);
}

AlignmentResult SmithWaterman::align(const std::string& ref, const std::string& query) {
    int m = ref.length();
    int n = query.length();
    
    std::vector<std::vector<int>> H(m + 1, std::vector<int>(n + 1, 0));
    std::vector<std::vector<int>> E(m + 1, std::vector<int>(n + 1, 0));
    std::vector<std::vector<int>> F(m + 1, std::vector<int>(n + 1, 0));
    std::vector<std::vector<int>> traceback(m + 1, std::vector<int>(n + 1, 0));
    
    int maxScore = 0;
    int maxI = 0, maxJ = 0;
    
    for (int i = 1; i <= m; i++) {
        for (int j = 1; j <= n; j++) {
            E[i][j] = std::max(H[i][j-1] + gapOpenScore, E[i][j-1] + gapExtendScore);
            F[i][j] = std::max(H[i-1][j] + gapOpenScore, F[i-1][j] + gapExtendScore);
            
            int match = (ref[i-1] == query[j-1]) ? matchScore : mismatchScore;
            H[i][j] = max3(0, H[i-1][j-1] + match, std::max(E[i][j], F[i][j]));
            
            if (H[i][j] > maxScore) {
                maxScore = H[i][j];
                maxI = i;
                maxJ = j;
            }
            
            if (H[i][j] == H[i-1][j-1] + match) traceback[i][j] = 1;
            else if (H[i][j] == F[i][j]) traceback[i][j] = 2;
            else if (H[i][j] == E[i][j]) traceback[i][j] = 3;
        }
    }
    
    std::string alignedRef, alignedQuery;
    int i = maxI, j = maxJ;
    int startI = i, startJ = j;
    
    while (i > 0 && j > 0 && H[i][j] > 0) {
        startI = i;
        startJ = j;
        if (traceback[i][j] == 1) {
            alignedRef = ref[i-1] + alignedRef;
            alignedQuery = query[j-1] + alignedQuery;
            i--; j--;
        } else if (traceback[i][j] == 2) {
            alignedRef = ref[i-1] + alignedRef;
            alignedQuery = "-" + alignedQuery;
            i--;
        } else {
            alignedRef = "-" + alignedRef;
            alignedQuery = query[j-1] + alignedQuery;
            j--;
        }
    }
    
    AlignmentResult result;
    result.score = maxScore;
    result.startPosRef = startI - 1;
    result.startPosQuery = startJ - 1;
    result.endPosRef = maxI - 1;
    result.endPosQuery = maxJ - 1;
    result.alignedRef = alignedRef;
    result.alignedQuery = alignedQuery;
    result.cigar = generateCigar(alignedRef, alignedQuery);
    
    return result;
}

std::string SmithWaterman::generateCigar(const std::string& alignedRef, const std::string& alignedQuery) {
    std::string cigar;
    int count = 0;
    char op = 0;
    
    for (size_t i = 0; i < alignedRef.length(); i++) {
        char currentOp;
        if (alignedRef[i] == '-') currentOp = 'I';
        else if (alignedQuery[i] == '-') currentOp = 'D';
        else if (alignedRef[i] == alignedQuery[i]) currentOp = 'M';
        else currentOp = 'M';
        
        if (currentOp != op && op != 0) {
            cigar += std::to_string(count) + op;
            count = 0;
        }
        op = currentOp;
        count++;
    }
    if (count > 0) {
        cigar += std::to_string(count) + op;
    }
    
    return cigar;
}

std::vector<Variant> SmithWaterman::callVariants(const std::string& ref, const std::string& query, 
                                                  const AlignmentResult& alignment) {
    std::vector<Variant> variants;
    
    const std::string& alnRef = alignment.alignedRef;
    const std::string& alnQuery = alignment.alignedQuery;
    
    int refPos = alignment.startPosRef;
    int queryPos = alignment.startPosQuery;
    
    size_t i = 0;
    while (i < alnRef.length()) {
        if (alnRef[i] != alnQuery[i]) {
            if (alnRef[i] == '-') {
                std::string insertion;
                while (i < alnRef.length() && alnRef[i] == '-') {
                    insertion += alnQuery[i];
                    i++;
                    queryPos++;
                }
                variants.push_back({refPos, "", insertion, "INS", 30});
            } else if (alnQuery[i] == '-') {
                std::string deletion;
                int delStart = refPos;
                while (i < alnRef.length() && alnQuery[i] == '-') {
                    deletion += alnRef[i];
                    i++;
                    refPos++;
                }
                variants.push_back({delStart, deletion, "", "DEL", 30});
            } else {
                std::string refAllele, altAllele;
                int snpStart = refPos;
                while (i < alnRef.length() && alnRef[i] != alnQuery[i] && 
                       alnRef[i] != '-' && alnQuery[i] != '-') {
                    refAllele += alnRef[i];
                    altAllele += alnQuery[i];
                    i++;
                    refPos++;
                    queryPos++;
                }
                if (refAllele.length() == 1 && altAllele.length() == 1) {
                    variants.push_back({snpStart, refAllele, altAllele, "SNP", 30});
                } else {
                    variants.push_back({snpStart, refAllele, altAllele, "MNP", 30});
                }
            }
        } else {
            i++;
            refPos++;
            queryPos++;
        }
    }
    
    return variants;
}

std::vector<Variant> SmithWaterman::processFastqChunk(const std::string& refSequence, 
                                                       const std::vector<std::string>& reads) {
    std::vector<Variant> allVariants;
    
    for (const std::string& read : reads) {
        AlignmentResult alignment = align(refSequence, read);
        if (alignment.score > 20) {
            std::vector<Variant> variants = callVariants(refSequence, read, alignment);
            allVariants.insert(allVariants.end(), variants.begin(), variants.end());
        }
    }
    
    return allVariants;
}

extern "C" {
    JNIEXPORT jobjectArray JNICALL Java_com_bioinf_compute_SmithWatermanAligner_processReadsNative(
        JNIEnv* env, jobject obj, jstring refSequence, jobjectArray reads) {
        
        const char* refStr = env->GetStringUTFChars(refSequence, 0);
        std::string ref(refStr);
        env->ReleaseStringUTFChars(refSequence, refStr);
        
        int len = env->GetArrayLength(reads);
        std::vector<std::string> readList;
        readList.reserve(len);
        
        for (int i = 0; i < len; i++) {
            jstring jRead = (jstring)env->GetObjectArrayElement(reads, i);
            if (jRead == nullptr) {
                continue;
            }
            const char* readStr = env->GetStringUTFChars(jRead, 0);
            if (readStr != nullptr) {
                readList.emplace_back(readStr);
                env->ReleaseStringUTFChars(jRead, readStr);
            }
            env->DeleteLocalRef(jRead);
        }
        
        SmithWaterman sw;
        std::vector<Variant> variants = sw.processFastqChunk(ref, readList);
        
        jclass variantClass = env->FindClass("com/bioinf/compute/Variant");
        if (variantClass == nullptr) {
            return nullptr;
        }
        
        jmethodID constructor = env->GetMethodID(variantClass, "<init>", 
            "(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;I)V");
        if (constructor == nullptr) {
            env->DeleteLocalRef(variantClass);
            return nullptr;
        }
        
        jobjectArray result = env->NewObjectArray(variants.size(), variantClass, nullptr);
        if (result == nullptr) {
            env->DeleteLocalRef(variantClass);
            return nullptr;
        }
        
        for (size_t i = 0; i < variants.size(); i++) {
            const Variant& v = variants[i];
            
            jstring refStrObj = env->NewStringUTF(v.ref.c_str());
            jstring altStrObj = env->NewStringUTF(v.alt.c_str());
            jstring typeStrObj = env->NewStringUTF(v.type.c_str());
            
            if (refStrObj == nullptr || altStrObj == nullptr || typeStrObj == nullptr) {
                if (refStrObj) env->DeleteLocalRef(refStrObj);
                if (altStrObj) env->DeleteLocalRef(altStrObj);
                if (typeStrObj) env->DeleteLocalRef(typeStrObj);
                continue;
            }
            
            jobject variantObj = env->NewObject(variantClass, constructor,
                v.pos, refStrObj, altStrObj, typeStrObj, v.quality);
            
            if (variantObj != nullptr) {
                env->SetObjectArrayElement(result, i, variantObj);
                env->DeleteLocalRef(variantObj);
            }
            
            env->DeleteLocalRef(refStrObj);
            env->DeleteLocalRef(altStrObj);
            env->DeleteLocalRef(typeStrObj);
        }
        
        env->DeleteLocalRef(variantClass);
        
        return result;
    }
    
    JNIEXPORT void JNICALL Java_com_bioinf_compute_SmithWatermanAligner_releaseNativeMemory(
        JNIEnv* env, jobject obj) {
        std::lock_guard<std::mutex> lock(cacheMutex);
        for (auto& pair : stringCache) {
            delete pair.second;
        }
        stringCache.clear();
    }
}
