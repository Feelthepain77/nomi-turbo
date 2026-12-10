#include "nomiturbo_index.hpp"

#include <algorithm>
#include <cstring>
#include <fstream>
#include <unordered_map>

#ifdef _WIN32
#define NOMINMAX
#include <windows.h>
#else
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#endif

namespace nomiturbo {

namespace {

inline char ascii_lower(char c) {
    return (c >= 'A' && c <= 'Z') ? static_cast<char>(c + ('a' - 'A')) : c;
}

std::string to_ascii_lower(const std::string& s) {
    std::string out;
    out.resize(s.size());
    for (size_t i = 0; i < s.size(); ++i) {
        out[i] = ascii_lower(s[i]);
    }
    return out;
}

inline uint32_t pack_trigram(const char* p) {
    return static_cast<uint32_t>(static_cast<uint8_t>(p[0])) |
           (static_cast<uint32_t>(static_cast<uint8_t>(p[1])) << 8) |
           (static_cast<uint32_t>(static_cast<uint8_t>(p[2])) << 16);
}

std::vector<std::string> split_tokens(const std::string& lowered) {
    std::vector<std::string> tokens;
    size_t i = 0;
    const size_t n = lowered.size();
    while (i < n) {
        while (i < n && lowered[i] == ' ') ++i;
        size_t start = i;
        while (i < n && lowered[i] != ' ') ++i;
        if (i > start) {
            tokens.emplace_back(lowered.data() + start, i - start);
        }
    }
    return tokens;
}

inline bool mem_contains(const char* haystack, size_t hlen, const char* needle, size_t nlen) {
    if (nlen == 0) return true;
    if (nlen > hlen) return false;
    const char first = needle[0];
    const size_t limit = hlen - nlen;
    for (size_t i = 0; i <= limit; ++i) {
        if (haystack[i] == first && std::memcmp(haystack + i, needle, nlen) == 0) {
            return true;
        }
    }
    return false;
}

} // namespace

bool build_index_file(const std::string& path, const std::vector<std::string>& entries) {
    const uint32_t count = static_cast<uint32_t>(entries.size());

    std::string string_pool;
    size_t estimated_bytes = 0;
    for (const auto& e : entries) estimated_bytes += e.size();
    string_pool.reserve(estimated_bytes);

    std::vector<EntryDesc> entry_descs;
    entry_descs.resize(count);

    std::unordered_map<uint32_t, std::vector<uint32_t>> trigram_map;
    trigram_map.reserve(16384);

    std::vector<uint32_t> local_trigrams;
    local_trigrams.reserve(256);

    for (uint32_t id = 0; id < count; ++id) {
        std::string lower = to_ascii_lower(entries[id]);
        entry_descs[id].offset = static_cast<uint32_t>(string_pool.size());
        entry_descs[id].length = static_cast<uint32_t>(lower.size());
        string_pool.append(lower);

        if (lower.size() >= 3) {
            local_trigrams.clear();
            const size_t limit = lower.size() - 2;
            for (size_t i = 0; i < limit; ++i) {
                local_trigrams.push_back(pack_trigram(lower.data() + i));
            }
            std::sort(local_trigrams.begin(), local_trigrams.end());
            local_trigrams.erase(std::unique(local_trigrams.begin(), local_trigrams.end()), local_trigrams.end());

            for (uint32_t tri : local_trigrams) {
                trigram_map[tri].push_back(id);
            }
        }
    }

    std::vector<uint32_t> sorted_keys;
    sorted_keys.reserve(trigram_map.size());
    for (const auto& kv : trigram_map) {
        sorted_keys.push_back(kv.first);
    }
    std::sort(sorted_keys.begin(), sorted_keys.end());

    std::vector<TrigramBucket> buckets;
    buckets.reserve(sorted_keys.size());

    std::vector<uint32_t> postings;
    for (uint32_t key : sorted_keys) {
        const auto& vec = trigram_map[key];
        TrigramBucket b;
        b.key = key;
        b.offset = static_cast<uint32_t>(postings.size());
        b.count = static_cast<uint32_t>(vec.size());
        buckets.push_back(b);
        postings.insert(postings.end(), vec.begin(), vec.end());
    }

    NmtiHeader header{};
    header.magic = NMTI_MAGIC;
    header.version = NMTI_VERSION;
    header.entry_count = count;
    header.trigram_bucket_count = static_cast<uint32_t>(buckets.size());

    uint64_t cursor = sizeof(NmtiHeader);
    header.string_pool_offset = cursor;
    header.string_pool_size = string_pool.size();
    cursor += header.string_pool_size;

    const uint64_t pad_pool = (8 - (cursor & 7)) & 7;
    cursor += pad_pool;

    header.entry_table_offset = cursor;
    cursor += static_cast<uint64_t>(entry_descs.size()) * sizeof(EntryDesc);

    header.bucket_table_offset = cursor;
    cursor += static_cast<uint64_t>(buckets.size()) * sizeof(TrigramBucket);

    const uint64_t pad_buckets = (8 - (cursor & 7)) & 7;
    cursor += pad_buckets;

    header.postings_offset = cursor;
    header.postings_count = static_cast<uint32_t>(postings.size());
    header.reserved = 0;

    const std::string tmp_path = path + ".tmp";
    std::ofstream ofs(tmp_path, std::ios::binary | std::ios::trunc);
    if (!ofs) return false;

    const char zeros[8] = {0};
    ofs.write(reinterpret_cast<const char*>(&header), sizeof(header));
    if (!string_pool.empty()) {
        ofs.write(string_pool.data(), static_cast<std::streamsize>(string_pool.size()));
    }
    if (pad_pool > 0) ofs.write(zeros, static_cast<std::streamsize>(pad_pool));
    if (!entry_descs.empty()) {
        ofs.write(reinterpret_cast<const char*>(entry_descs.data()),
                  static_cast<std::streamsize>(entry_descs.size() * sizeof(EntryDesc)));
    }
    if (!buckets.empty()) {
        ofs.write(reinterpret_cast<const char*>(buckets.data()),
                  static_cast<std::streamsize>(buckets.size() * sizeof(TrigramBucket)));
    }
    if (pad_buckets > 0) ofs.write(zeros, static_cast<std::streamsize>(pad_buckets));
    if (!postings.empty()) {
        ofs.write(reinterpret_cast<const char*>(postings.data()),
                  static_cast<std::streamsize>(postings.size() * sizeof(uint32_t)));
    }

    ofs.flush();
    bool ok = ofs.good();
    ofs.close();
    if (!ok) return false;

    std::remove(path.c_str());
    return std::rename(tmp_path.c_str(), path.c_str()) == 0;
}

uint64_t hash_file_fnv1a(const std::string& path) {
    std::ifstream ifs(path, std::ios::binary);
    if (!ifs) return 0;

    uint64_t hash = 14695981039346656037ULL;
    char buf[16384];
    while (ifs) {
        ifs.read(buf, sizeof(buf));
        std::streamsize n = ifs.gcount();
        for (std::streamsize i = 0; i < n; ++i) {
            hash ^= static_cast<uint8_t>(buf[i]);
            hash *= 1099511628211ULL;
        }
    }
    return hash;
}

MappedIndex::~MappedIndex() {
    close();
}

bool MappedIndex::open(const std::string& path) {
    close();

#ifdef _WIN32
    HANDLE hFile = CreateFileA(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr,
                               OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (hFile == INVALID_HANDLE_VALUE) return false;

    LARGE_INTEGER size;
    if (!GetFileSizeEx(hFile, &size) || size.QuadPart < static_cast<LONGLONG>(sizeof(NmtiHeader))) {
        CloseHandle(hFile);
        return false;
    }

    HANDLE hMap = CreateFileMappingA(hFile, nullptr, PAGE_READONLY, 0, 0, nullptr);
    if (!hMap) {
        CloseHandle(hFile);
        return false;
    }

    void* ptr = MapViewOfFile(hMap, FILE_MAP_READ, 0, 0, 0);
    if (!ptr) {
        CloseHandle(hMap);
        CloseHandle(hFile);
        return false;
    }

    file_handle_ = hFile;
    map_handle_ = hMap;
    data_ = static_cast<const uint8_t*>(ptr);
    file_size_ = static_cast<size_t>(size.QuadPart);
#else
    int fd = ::open(path.c_str(), O_RDONLY);
    if (fd < 0) return false;

    struct stat st{};
    if (::fstat(fd, &st) != 0 || st.st_size < static_cast<off_t>(sizeof(NmtiHeader))) {
        ::close(fd);
        return false;
    }

    void* ptr = ::mmap(nullptr, static_cast<size_t>(st.st_size), PROT_READ, MAP_PRIVATE, fd, 0);
    if (ptr == MAP_FAILED) {
        ::close(fd);
        return false;
    }

    fd_ = fd;
    data_ = static_cast<const uint8_t*>(ptr);
    file_size_ = static_cast<size_t>(st.st_size);
#endif

    header_ = reinterpret_cast<const NmtiHeader*>(data_);
    if (header_->magic != NMTI_MAGIC || header_->version != NMTI_VERSION) {
        close();
        return false;
    }

    if (header_->string_pool_offset + header_->string_pool_size > file_size_ ||
        header_->entry_table_offset + static_cast<uint64_t>(header_->entry_count) * sizeof(EntryDesc) > file_size_ ||
        header_->bucket_table_offset + static_cast<uint64_t>(header_->trigram_bucket_count) * sizeof(TrigramBucket) > file_size_ ||
        header_->postings_offset + static_cast<uint64_t>(header_->postings_count) * sizeof(uint32_t) > file_size_) {
        close();
        return false;
    }

    string_pool_ = reinterpret_cast<const char*>(data_ + header_->string_pool_offset);
    entries_ = reinterpret_cast<const EntryDesc*>(data_ + header_->entry_table_offset);
    buckets_ = reinterpret_cast<const TrigramBucket*>(data_ + header_->bucket_table_offset);
    postings_ = reinterpret_cast<const uint32_t*>(data_ + header_->postings_offset);
    return true;
}

void MappedIndex::close() {
    if (data_) {
#ifdef _WIN32
        UnmapViewOfFile(data_);
        if (map_handle_) CloseHandle(static_cast<HANDLE>(map_handle_));
        if (file_handle_) CloseHandle(static_cast<HANDLE>(file_handle_));
        map_handle_ = nullptr;
        file_handle_ = nullptr;
#else
        ::munmap(const_cast<uint8_t*>(data_), file_size_);
        if (fd_ >= 0) ::close(fd_);
        fd_ = -1;
#endif
        data_ = nullptr;
        file_size_ = 0;
        header_ = nullptr;
        string_pool_ = nullptr;
        entries_ = nullptr;
        buckets_ = nullptr;
        postings_ = nullptr;
    }
}

const TrigramBucket* MappedIndex::find_bucket(uint32_t trigram_key) const {
    uint32_t lo = 0;
    uint32_t hi = header_->trigram_bucket_count;
    while (lo < hi) {
        uint32_t mid = lo + ((hi - lo) >> 1);
        uint32_t k = buckets_[mid].key;
        if (k < trigram_key) {
            lo = mid + 1;
        } else if (k > trigram_key) {
            hi = mid;
        } else {
            return &buckets_[mid];
        }
    }
    return nullptr;
}

bool MappedIndex::entry_contains_all_tokens(uint32_t entry_id, const std::vector<std::string>& tokens) const {
    const EntryDesc& desc = entries_[entry_id];
    const char* str = string_pool_ + desc.offset;
    for (const auto& tok : tokens) {
        if (!mem_contains(str, desc.length, tok.data(), tok.size())) {
            return false;
        }
    }
    return true;
}

std::vector<int32_t> MappedIndex::query(const std::string& query_str, uint32_t max_results) const {
    std::vector<int32_t> result;
    if (!data_ || header_->entry_count == 0) return result;

    std::string lowered = to_ascii_lower(query_str);
    auto tokens = split_tokens(lowered);
    if (tokens.empty()) return result;

    std::vector<const TrigramBucket*> candidate_buckets;
    for (const auto& tok : tokens) {
        if (tok.size() >= 3) {
            const size_t limit = tok.size() - 2;
            for (size_t i = 0; i < limit; ++i) {
                const TrigramBucket* b = find_bucket(pack_trigram(tok.data() + i));
                if (!b) return result;
                candidate_buckets.push_back(b);
            }
        }
    }

    if (candidate_buckets.empty()) {
        for (uint32_t id = 0; id < header_->entry_count; ++id) {
            if (entry_contains_all_tokens(id, tokens)) {
                result.push_back(static_cast<int32_t>(id));
                if (max_results > 0 && result.size() >= max_results) break;
            }
        }
        return result;
    }

    std::sort(candidate_buckets.begin(), candidate_buckets.end(),
              [](const TrigramBucket* a, const TrigramBucket* b) { return a->count < b->count; });

    const TrigramBucket* first = candidate_buckets[0];
    std::vector<uint32_t> candidates(postings_ + first->offset,
                                     postings_ + first->offset + first->count);
    std::vector<uint32_t> next_candidates;

    const size_t intersect_limit = std::min<size_t>(candidate_buckets.size(), 4);
    for (size_t bi = 1; bi < intersect_limit && !candidates.empty(); ++bi) {
        const TrigramBucket* b = candidate_buckets[bi];
        const uint32_t* p_begin = postings_ + b->offset;
        const uint32_t* p_end = p_begin + b->count;

        next_candidates.clear();
        next_candidates.reserve(std::min(candidates.size(), static_cast<size_t>(b->count)));
        std::set_intersection(candidates.begin(), candidates.end(),
                              p_begin, p_end,
                              std::back_inserter(next_candidates));
        candidates.swap(next_candidates);
    }

    result.reserve(candidates.size());
    for (uint32_t id : candidates) {
        if (entry_contains_all_tokens(id, tokens)) {
            result.push_back(static_cast<int32_t>(id));
            if (max_results > 0 && result.size() >= max_results) break;
        }
    }
    return result;
}

} // namespace nomiturbo
